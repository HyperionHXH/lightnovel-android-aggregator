#if MIXN_USB_ACCEPTANCE
import SwiftUI

@MainActor struct USBReaderAcceptanceView: View {
    @EnvironmentObject private var app: AppStore
    @StateObject private var reader = ReaderState()
    @State private var novel: Novel?
    @State private var command: ReaderWebCommand?
    @State private var results: [String] = []
    @State private var status = "Mixn USB 验收"

    var body: some View {
        VStack(spacing: 4) {
            Text(status).font(.caption)
            if let novel, reader.content?.chapter.novelKey == novel.key, let render = reader.render {
                ReaderWebView(documentID: render.id, html: render.html, settings: render.settings,
                              restoreParagraph: render.paragraph, restorePercent: render.percent,
                              restoreAtEnd: render.atEnd, command: command,
                              onSettled: { reader.settled($0, app: app, novel: novel) },
                              onControls: {}, onBoundary: { reader.boundary($0, app: app, novel: novel) },
                              onImage: { _, _ in }, onError: { reader.documentFailed($0) })
            } else {
                Spacer()
            }
        }
        .task { await run() }
    }

    private func run() async {
        guard let runID = ProcessInfo.processInfo.environment["MIXN_USB_RUN"],
              UUID(uuidString: runID) != nil,
              let source = Bundle.main.object(forInfoDictionaryKey: "MixnAcceptanceSource") as? String else {
            status = "请从 USB 验收脚本启动"
            return
        }
        var failure: String?
        do {
            var settings = app.preferences.reader
            settings.mode = .scroll
            app.preferences.reader = settings
            for id in SourceID.allCases {
                status = "验收：\(id.title)"
                try await checkReader(id)
                try await checkDownload(id)
            }
        } catch {
            failure = error.localizedDescription
        }
        let report = Report(runId: runID, source: source, passed: failure == nil, results: results, error: failure)
        do {
            let documents = try FileManager.default.url(for: .documentDirectory, in: .userDomainMask,
                                                        appropriateFor: nil, create: true)
            try JSONEncoder().encode(report).write(to: documents.appendingPathComponent("mixn-usb-result.json"), options: .atomic)
            status = failure.map { "验收失败：\($0)" } ?? "验收通过 · \(results.count) 项"
        } catch {
            status = "无法写入验收报告：\(error.localizedDescription)"
        }
    }

    private func checkReader(_ id: SourceID) async throws {
        let feed = try await app.source(id).discover(feed: .popular, page: 1, pageSize: 4)
        guard let book = feed.items.first, book.key.source == id else { throw Failure("来源未返回验收作品") }
        novel = book
        let second = ResourceKey(id, "2")
        let third = ResourceKey(id, "3")
        if reader.content == nil {
            reader.start(app: app, novel: book, chapter: second)
        } else {
            reader.loadCatalog(app: app, novel: book)
            reader.load(app: app, novel: book, chapter: second)
        }
        try await wait("指定章节") { settled(in: second) }
        guard reader.mandatoryFont == (id == .shelf) else { throw Failure("来源字体状态不符") }
        results.append("\(id.rawValue):open")

        command = ReaderWebCommand(action: .seek(0.5))
        try await wait("写入阅读位置") {
            guard let progress = app.library.progress[book.id] else { return false }
            return progress.chapterKey == second && progress.paragraphIndex > 0 && progress.percent > 30
        }
        let saved = reader.viewport
        try await wait("分卷目录") {
            !reader.catalogLoading && reader.catalog.flatMap(\.chapters).contains { $0.key == third }
        }
        reader.load(app: app, novel: book, chapter: second)
        try await wait("恢复阅读位置") { settled(in: second) }
        guard reader.viewport.paragraph == saved.paragraph else { throw Failure("阅读位置未恢复") }
        results.append("\(id.rawValue):resume")

        reader.boundary(1, app: app, novel: book)
        try await wait("跨卷下一章") { settled(in: third) }
        guard reader.content?.chapter.volumeKey.remoteID == "v2" else { throw Failure("下一章分卷不符") }
        results.append("\(id.rawValue):next")
    }

    private func checkDownload(_ id: SourceID) async throws {
        guard let book = novel, let source = app.source(id) as? UITestSource else {
            throw Failure("缺少下载验收来源")
        }
        let volumes = try await source.volumes(key: book.key, page: 1)
        guard let volume = volumes.items.first else { throw Failure("缺少验收分卷") }
        let first = ResourceKey(id, "1"), second = ResourceKey(id, "2")
        try app.library.setWifiOnly(false)
        source.rateLimitedChapter = second
        try await app.library.enqueue(novel: book, volumes: [volume], source: source, fonts: app.fonts)
        guard source.downloadThrottleCount == 1,
              let firstChapter = try app.library.savedChapter(novel: book.key, chapter: first),
              let secondChapter = try app.library.savedChapter(novel: book.key, chapter: second),
              !firstChapter.bodyText.isEmpty, !secondChapter.bodyText.isEmpty,
              id != .shelf || secondChapter.fontURL?.isFileURL == true else {
            throw Failure("限流后未完整保存离线章节")
        }
        results.append("\(id.rawValue):download-retry")
    }

    private func settled(in key: ResourceKey) -> Bool {
        reader.content?.chapter.key == key && reader.render != nil && !reader.loading && !reader.preparingDocument
    }

    private func wait(_ stage: String, until done: () -> Bool) async throws {
        let deadline = ProcessInfo.processInfo.systemUptime + 65
        while ProcessInfo.processInfo.systemUptime < deadline {
            if let error = reader.error { throw Failure("\(stage)：\(error)") }
            if done() { return }
            try await Task.sleep(nanoseconds: 100_000_000)
        }
        throw Failure("\(stage)超时")
    }

    private struct Failure: LocalizedError {
        let errorDescription: String?
        init(_ message: String) { errorDescription = message }
    }

    private struct Report: Encodable {
        let runId: String
        let source: String
        let passed: Bool
        let results: [String]
        let error: String?
    }
}
#endif
