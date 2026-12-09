#!/usr/bin/env python3
"""Run the isolated Mixn reader candidate on a paired USB iPhone (iOS 15–16)."""
import argparse
import asyncio
import json
from pathlib import Path
import re
import subprocess
import sys
import time
from uuid import uuid4

from verify_artifacts import sha, verify_ipa

BUNDLE = 'io.github.hyperionhxh.mixn.acceptance'
RESULT = 'mixn-usb-result.json'
CHECKS = [f'{source}:{step}' for source in ('light_novel_kingdom', 'light_novel_shelf')
          for step in ('open', 'resume', 'next', 'download-retry')]


def pmd(*args, udid=None, **options):
    command = [sys.executable, '-X', 'utf8', '-m', 'pymobiledevice3', *args]
    if udid is not None:
        command.extend(('--udid', udid))
    return subprocess.run(command, timeout=options.pop('timeout', 90), check=True, **options)


def select_device(devices, requested):
    candidates = [d for d in devices if d.get('ConnectionType') == 'USB'
                  and (requested is None or d.get('UniqueDeviceID') == requested)]
    if len(candidates) != 1:
        raise ValueError('Connect exactly one trusted USB iPhone or select one with --udid')
    device = candidates[0]
    version = device.get('ProductVersion', '')
    if not device.get('ProductType', '').startswith('iPhone') or version.split('.')[0] not in {'15', '16'}:
        raise ValueError('USB runner requires a paired iPhone on iOS 15 or 16')
    return device


async def require_unlocked(udid):
    from pymobiledevice3.lockdown import create_using_usbmux

    client = await create_using_usbmux(udid, autopair=False, connection_type='USB')
    try:
        if not client.paired or await client.get_value(key='PasswordProtected') is not False:
            raise ValueError('Unlock the paired USB iPhone before running acceptance')
    finally:
        await client.close()


def validate(artifacts, source):
    if not re.fullmatch(r'[0-9a-f]{40}', source):
        raise ValueError('--source requires the full lower-case commit SHA')
    ipa = artifacts / 'Mixn-acceptance.ipa'
    info = verify_ipa(ipa, usb=True)
    if info['MixnAcceptanceSource'] != source:
        raise ValueError('IPA is not from the requested source commit')
    return ipa


def wait_for_report(output, udid, run_id, timeout):
    report = output / RESULT
    deadline = time.monotonic() + timeout
    while (remaining := deadline - time.monotonic()) > 0:
        try:
            pmd('apps', 'pull', BUNDLE, f'/Documents/{RESULT}', str(report), '--documents',
                udid=udid, capture_output=True, timeout=min(remaining, 10))
        except subprocess.CalledProcessError:
            pass  # The app atomically writes the report after all steps settle.
        except subprocess.TimeoutExpired:
            pass
        else:
            if report.is_file():
                data = json.loads(report.read_text(encoding='utf-8'))
                if data.get('runId') == run_id:
                    return data
        time.sleep(min(1, max(0, deadline - time.monotonic())))
    raise ValueError('No report from this launch; unlock the iPhone and check the acceptance app screen')


def run(args):
    ipa = validate(args.artifacts, args.source)
    if args.timeout <= 0:
        raise ValueError('--timeout must be positive')
    args.output.mkdir(parents=True, exist_ok=False)
    devices = json.loads(pmd('usbmux', 'list', capture_output=True).stdout)
    device = select_device(devices, args.udid)
    udid = device['UniqueDeviceID']
    run_id = str(uuid4())
    receipt = {'source': args.source, 'candidateIpaSha256': sha(ipa), 'runId': run_id,
               'device': {k: device[k] for k in ('ConnectionType', 'ProductType', 'ProductVersion')}, 'passed': False}
    try:
        asyncio.run(asyncio.wait_for(require_unlocked(udid), timeout=12))
        pmd('mounter', 'auto-mount', udid=udid)
        if args.install:
            # Install/update only the verified acceptance identity. Never uninstall anything.
            pmd('apps', 'install', str(ipa), udid=udid)
        pmd('developer', 'dvt', 'launch', BUNDLE, '--kill-existing',
            '--env', f'MIXN_USB_RUN={run_id}', udid=udid)
        data = wait_for_report(args.output, udid, run_id, args.timeout)
        screenshot = args.output / 'reader.png'
        pmd('developer', 'dvt', 'screenshot', str(screenshot), udid=udid)
        with screenshot.open('rb') as stream:
            if stream.read(8) != b'\x89PNG\r\n\x1a\n':
                raise ValueError('Device did not return a PNG screenshot')
        if data.get('source') != args.source:
            raise ValueError('Installed acceptance app does not match the candidate commit')
        if data.get('passed') is not True or data.get('results') != CHECKS or data.get('error'):
            raise ValueError(f'Device checks failed: {data.get("error") or data.get("results")}')
        receipt.update(passed=True, results=CHECKS, screenshotSha256=sha(screenshot))
        print(f'{len(CHECKS)} USB reader/download checks passed: {args.output}')
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        receipt['error'] = str(error).replace(udid, '[USB iPhone]')
        raise ValueError(receipt['error']) from None
    finally:
        (args.output / 'receipt.json').write_text(json.dumps(receipt, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('artifacts', type=Path, help='extracted mixn-ios-usb-acceptance artifact')
    parser.add_argument('--source', required=True, help='exact Actions source commit SHA')
    parser.add_argument('--output', type=Path, required=True, help='new evidence directory')
    parser.add_argument('--udid', help='explicit connected USB device when more than one is available')
    parser.add_argument('--timeout', type=int, default=210, help='report wait in seconds')
    parser.add_argument('--install', action='store_true', help='install/update only the isolated acceptance app')
    try:
        run(parser.parse_args())
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        parser.exit(1, f'{error}\n')


if __name__ == '__main__':
    main()
