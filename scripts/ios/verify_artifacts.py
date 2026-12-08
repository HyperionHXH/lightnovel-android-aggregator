#!/usr/bin/env python3
"""Read-only delivery validator: integrity is not equivalent to visual acceptance."""
import argparse
import hashlib
import json
import pathlib
import plistlib
import re
import subprocess
import zipfile


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify_tour(root, ffprobe):
    data = json.loads((root / 'manifest.json').read_text(encoding='utf-8'))
    if data.get('xcodeExit') != 0 or data.get('errors'):
        raise ValueError('UI test or capture host failed')
    captures = data['captures']
    if [c['name'] for c in captures] != data['expected']:
        raise ValueError('Incomplete or reordered route evidence')
    if len({c['sha256'] for c in captures}) != len(captures):
        raise ValueError('Duplicate screenshot frames')
    from PIL import Image
    for i, item in enumerate(captures):
        path = (root / item['file']).resolve()
        if root.resolve() not in path.parents or not path.is_file():
            raise ValueError('Invalid screenshot path')
        if item['order'] != i + 1 or path.stat().st_size != item['bytes'] or sha(path) != item['sha256']:
            raise ValueError('Screenshot bytes/hash/order mismatch')
        with Image.open(path) as image:
            if list(image.size) != [item['width'], item['height']] or min(image.size) < 300:
                raise ValueError('Screenshot geometry mismatch')
            image.verify()
    exports = data.get('exports', [])
    if {pathlib.Path(item['file']).suffix for item in exports} != {'.epub', '.txt'} or len(exports) != 2:
        raise ValueError('Missing real native EPUB and TXT exports')
    for item in exports:
        path = (root / item['file']).resolve()
        if root.resolve() not in path.parents or path.stat().st_size != item['bytes'] or sha(path) != item['sha256']:
            raise ValueError('Native export integrity mismatch')
        if path.suffix == '.epub':
            with zipfile.ZipFile(path) as archive:
                if archive.testzip() or archive.namelist()[0] != 'mimetype' or archive.read('mimetype') != b'application/epub+zip':
                    raise ValueError('Native EPUB container invalid')
                import xml.etree.ElementTree as ET
                for name in archive.namelist():
                    if name.endswith(('.xhtml', '.xml', '.opf')):
                        ET.fromstring(archive.read(name))
                chapters = [n for n in archive.namelist() if n.startswith('OEBPS/chapter-') and n.endswith('.xhtml')]
                if len(chapters) != 4:
                    raise ValueError('Native EPUB lost downloaded chapters')
        elif '第50段' not in path.read_text(encoding='utf-8'):
            raise ValueError('Native TXT lost complete UTF-8 body')
    video = data['video']
    path = root / video['file']
    if path.stat().st_size != video['bytes'] or sha(path) != video['sha256']:
        raise ValueError('Recording integrity mismatch')
    probe = json.loads(subprocess.check_output([ffprobe, '-v', 'error', '-count_frames', '-select_streams', 'v:0',
                                               '-show_entries', 'stream=width,height,nb_read_frames:format=duration',
                                               '-of', 'json', str(path)], text=True))
    stream = probe['streams'][0]
    if int(stream['nb_read_frames']) < 24 or float(probe['format']['duration']) < 3 or min(stream['width'], stream['height']) < 300:
        raise ValueError('Recording has insufficient decodable video')
    print(f'Integrity verified: {len(captures)} native screenshots; {stream["nb_read_frames"]} video frames; {probe["format"]["duration"]}s')


def verify_ipa(path, *, usb=False):
    with zipfile.ZipFile(path) as archive:
        if archive.testzip():
            raise ValueError('Corrupt IPA')
        plist_paths = [n for n in archive.namelist() if n.startswith('Payload/') and n.count('/') == 2 and n.endswith('/Info.plist')]
        if len(plist_paths) != 1:
            raise ValueError('IPA must contain one device application')
        info = plistlib.loads(archive.read(plist_paths[0]))
        executable = plist_paths[0].rsplit('/', 1)[0] + '/' + info['CFBundleExecutable']
        bundle = 'io.github.hyperionhxh.mixn' + ('.acceptance' if usb else '')
        if executable not in archive.namelist() or info['CFBundleIdentifier'] != bundle:
            raise ValueError('Wrong IPA executable/bundle')
        if info.get('CFBundleSupportedPlatforms') != ['iPhoneOS']:
            raise ValueError('Simulator app is not a deliverable IPA')
        resources = executable.rsplit('/', 1)[0] + '/_CodeSignature/CodeResources'
        if any(n.endswith('embedded.mobileprovision') for n in archive.namelist()):
            raise ValueError('Unexpected provisioning profile')
        if usb and resources not in archive.namelist():
            raise ValueError('USB candidate is missing its ad-hoc signature')
        if not usb and any(n.endswith('_CodeSignature/CodeResources') for n in archive.namelist()):
            raise ValueError('Unexpected signing material in unsigned IPA')
        binary = archive.read(executable)
        forbidden_fixture_markers = [b'MIXN_UI_TEST', b'UITestEnvironment', b'UITestSource',
                                     '隔离 UI 验收夹具'.encode('utf-8')]
        if usb:
            provenance = json.loads(path.with_suffix('.json').read_text(encoding='utf-8'))
            source = info.get('MixnAcceptanceSource')
            if (not isinstance(source, str) or not re.fullmatch(r'[0-9a-f]{40}', source)
                    or provenance.get('sourceCommit') != source):
                raise ValueError('USB application source does not match build provenance')
            if b'MIXN_USB_RUN' not in binary:
                raise ValueError('USB fixture is missing from the application executable')
        elif 'MixnAcceptanceSource' in info or any(marker in binary for marker in (*forbidden_fixture_markers, b'MIXN_USB_RUN')):
            raise ValueError('DEBUG UI fixture leaked into the release executable')
    digest = sha(path)
    expected = path.with_suffix(path.suffix + '.sha256').read_text(encoding='utf-8').split()[0]
    if digest != expected:
        raise ValueError('Published checksum does not match IPA')
    if usb and any(provenance.get(key) != value for key, value in {
        'bundle': bundle, 'version': info['CFBundleShortVersionString'],
        'build': info['CFBundleVersion'], 'architectures': ['arm64'], 'unsigned': False, 'signing': 'ad-hoc',
        'name': path.name, 'bytes': path.stat().st_size, 'sha256': digest,
    }.items()):
        raise ValueError('USB artifact provenance does not match the verified IPA')
    kind = 'Ad-hoc USB IPA' if usb else 'Unsigned IPA'
    print(f'{kind} verified: {info["CFBundleShortVersionString"]}({info["CFBundleVersion"]}), {path.stat().st_size} bytes, sha256={digest}')
    return info


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--tour', type=pathlib.Path)
    parser.add_argument('--ipa', type=pathlib.Path)
    parser.add_argument('--ffprobe', default='ffprobe')
    parser.add_argument('--usb', action='store_true')
    args = parser.parse_args()
    if not args.tour and not args.ipa:
        parser.error('--tour and/or --ipa required')
    if args.tour:
        verify_tour(args.tour, args.ffprobe)
    if args.ipa:
        verify_ipa(args.ipa, usb=args.usb)
