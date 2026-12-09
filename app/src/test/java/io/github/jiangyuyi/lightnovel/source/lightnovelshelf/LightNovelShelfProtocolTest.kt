package io.github.jiangyuyi.lightnovel.source.lightnovelshelf

import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.source.SourceException
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LightNovelShelfProtocolTest {
    @Test
    fun `gzip response is decompressed and parsed`() {
        val payload = """{"Page":1,"TotalPages":2,"Data":[]}"""
        val envelope = Json.parseToJsonElement(
            """{"Success":true,"Response":"${gzipBase64(payload)}"}""",
        )

        val result = ShelfResponseDecoder().unwrap(envelope) as JsonObject

        assertEquals(2, result["TotalPages"]?.jsonPrimitive?.content?.toInt())
    }

    @Test
    fun `rate limited envelope is not reported as a server failure`() {
        val envelope = Json.parseToJsonElement(
            """{"Success":false,"Status":429,"Msg":"too many requests"}""",
        )

        val error = runCatching { ShelfResponseDecoder().unwrap(envelope) }.exceptionOrNull()

        assertTrue(error is SourceException)
        assertEquals(SourceErrorKind.RATE_LIMITED, (error as SourceException).kind)
    }

    @Test
    fun `search matches authors using the official combined title author mode`() = runTest {
        val legacyCover =
            "https://img.example/7.webp?placeholder=LEHV6nWB2yk8pyo0adR*#.7kCMdnj&t=signed-token"
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Page":2,"TotalPages":3,"Data":[{"Id":7,"Title":"书名","Cover":"$legacyCover","UserName":"小孤独","Author":"镰池和马","Introduction":"<p>第一段</p><br>第二段"}]}""",
                    ),
                ),
            ),
        )
        val gateway = gateway(hub)

        val result = gateway.search("  镰池和马  ", page = 2, pageSize = 20)

        assertEquals("GetBookList", hub.calls.single().first)
        val request = hub.calls.single().second as JsonObject
        assertEquals("\"镰池和马\"", request["KeyWords"]?.jsonPrimitive?.content)
        assertEquals("2", request["Page"]?.jsonPrimitive?.content)
        assertEquals("20", request["Size"]?.jsonPrimitive?.content)
        assertEquals(2, result.page)
        assertEquals(3, result.totalPages)
        assertEquals(7, result.items.single().id)
        assertEquals("镰池和马", result.items.single().authorName)
        assertEquals("第一段\n\n第二段", result.items.single().introduction)
        assertEquals(
            "https://img.example/7.webp?placeholder=LEHV6nWB2yk8pyo0adR*%23.7kCMdnj&t=signed-token",
            result.items.single().coverUrl,
        )
    }

    @Test
    fun `book list reads wrapped brief text and alternate field names`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(envelope("""{"Page":1,"TotalPages":1,"Data":[{"Id":7,"Title":"书名","Brief":{"Text":"列表简介"}}]}""")),
            ),
        )

        val result = gateway(hub).listBooks(ShelfBookOrder.LATEST, page = 1, pageSize = 20)

        assertEquals("列表简介", result.items.single().introduction)
    }

    @Test
    fun `list authors never fall back to uploader names`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(listOf(envelope(
                """{"Page":1,"TotalPages":1,"Data":[
                    {"Id":1,"Title":"只有上传者","UserName":"小孤独"},
                    {"Id":2,"Title":"真实作者优先","UserName":"小孤独","Author":"作者甲","Extra":{"classification":{"author":"作者乙"}}},
                    {"Id":3,"Title":"分类作者","userName":"小孤独","author":" ","extra":{"classification":{"author":"作者丙"}}}
                ]}""",
            ))),
        )

        val books = gateway(hub).listBooks(ShelfBookOrder.LATEST, page = 1, pageSize = 20).items

        assertNull(books[0].authorName)
        assertEquals("作者甲", books[1].authorName)
        assertEquals("作者丙", books[2].authorName)
    }

    @Test
    fun `detail author uses real author then classification and never the uploading user`() = runTest {
        val hub = RecordingHub(responses = ArrayDeque(listOf(
            envelope("""{"Book":{"Id":1,"Title":"书","Chapters":[],"Author":"作者甲","Extra":{"classification":{"author":"作者乙"}},"User":{"UserName":"上传者"}}}"""),
            envelope("""{"Book":{"Id":2,"Title":"书","Chapters":[],"Author":null,"Extra":{"classification":{"author":"作者乙"}},"User":{"UserName":"上传者"}}}"""),
            envelope("""{"Book":{"Id":3,"Title":"书","Chapters":[],"Author":" ","UserName":"上传者","User":{"UserName":"上传者"}}}"""),
        )))
        val service = gateway(hub)

        assertEquals("作者甲", service.getBookDetail(1).authorName)
        assertEquals("作者乙", service.getBookDetail(2).authorName)
        assertNull(service.getBookDetail(3).authorName)
    }

    @Test
    fun `already quoted title searches are not double wrapped`() = runTest {
        val hub = RecordingHub(responses = ArrayDeque(listOf(envelope(
            """{"Page":1,"TotalPages":1,"Data":[]}""",
        ))))

        gateway(hub).search(" \"魔法禁书目录\" ", page = 1, pageSize = 20)

        assertEquals(
            "\"魔法禁书目录\"",
            (hub.calls.single().second as JsonObject)["KeyWords"]?.jsonPrimitive?.content,
        )
    }

    @Test
    fun `cover normalization changes only raw hash inside placeholder`() {
        val encoded = "https://img.example/7.webp?placeholder=L%23abc&t=signed-token"
        val unrelatedFragment = "https://img.example/7.webp?t=signed-token#preview"

        assertEquals(encoded, normalizeShelfCoverUrl(encoded))
        assertEquals(unrelatedFragment, normalizeShelfCoverUrl(unrelatedFragment))
        assertNull(normalizeShelfCoverUrl(""))
        assertNull(normalizeShelfCoverUrl(null))
    }

    @Test
    fun `book detail reads current plural chapters and server sort numbers`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Book":{"Id":7,"Title":"书名","Chapters":[{"Id":30,"Title":"第三章","SortNum":12}]}}""",
                    ),
                ),
            ),
        )

        val detail = gateway(hub).getBookDetail(bookId = 7)

        assertEquals("GetBookInfo", hub.calls.single().first)
        assertEquals(30L, detail.chapters.single().id)
        assertEquals("第三章", detail.chapters.single().title)
        assertEquals(12, detail.chapters.single().sortNumber)
    }

    @Test
    fun `book detail keeps legacy singular chapters and positional sort fallback`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Book":{"Id":7,"Title":"书名","Chapter":[{"Id":10,"Title":"第一章"}]}}""",
                    ),
                ),
            ),
        )

        val detail = gateway(hub).getBookDetail(bookId = 7)

        assertEquals(1, detail.chapters.single().sortNumber)
    }

    @Test
    fun `book detail accepts lower camel case and nested data`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"data":{"book":{"id":7,"title":"书名","coverUrl":"https://img.example/7.webp","chapters":[{"id":10,"title":"第一章","sortNum":4}]}}}""",
                    ),
                ),
            ),
        )

        val detail = gateway(hub).getBookDetail(bookId = 7)

        assertEquals(7L, detail.id)
        assertEquals("书名", detail.title)
        assertEquals(4, detail.chapters.single().sortNumber)
    }

    @Test
    fun `book detail converts escaped newlines and html to readable synopsis`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(envelope("""{"Book":{"Id":7,"Title":"书名","Introduction":"<p>第一段\\n第二段</p><br><p>第三段</p>","Chapters":[]}}""")),
            ),
        )

        val detail = gateway(hub).getBookDetail(bookId = 7)

        assertEquals("第一段\n第二段\n\n第三段", detail.introduction)
    }

    @Test
    fun `book detail falls back when plural chapters is null`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Book":{"Id":7,"Title":"书名","Chapters":null,"Chapter":[{"Id":10,"Title":"第一章"}]}}""",
                    ),
                ),
            ),
        )

        val detail = gateway(hub).getBookDetail(bookId = 7)

        assertEquals(1, detail.chapters.size)
        assertEquals(1, detail.chapters.single().sortNumber)
    }

    @Test
    fun `book detail rejects duplicate explicit sort numbers`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(envelope("""{"Book":{"Id":7,"Title":"书名","Chapters":[{"Id":1,"Title":"一","SortNum":2},{"Id":2,"Title":"二","SortNum":2}]}}""")),
            ),
        )

        val error = runCatching { gateway(hub).getBookDetail(bookId = 7) }.exceptionOrNull()

        assertEquals(SourceErrorKind.PARSING, (error as SourceException).kind)
    }

    @Test
    fun `book detail distinguishes missing catalog from an empty catalog`() = runTest {
        val missingHub = RecordingHub(
            responses = ArrayDeque(listOf(envelope("""{"Book":{"Id":7,"Title":"书名"}}"""))),
        )
        val emptyHub = RecordingHub(
            responses = ArrayDeque(listOf(envelope("""{"Book":{"Id":7,"Title":"书名","Chapters":[]}}"""))),
        )

        val error = runCatching { gateway(missingHub).getBookDetail(bookId = 7) }.exceptionOrNull()
        val emptyDetail = gateway(emptyHub).getBookDetail(bookId = 7)

        assertTrue(error is SourceException)
        assertEquals(SourceErrorKind.PARSING, (error as SourceException).kind)
        assertTrue(emptyDetail.chapters.isEmpty())
    }

    @Test
    fun `novel content preserves chapter font url`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Chapter":{"Id":30,"BookId":7,"Title":"第三章","Content":"<p>正文</p>","Font":"/fonts/chapter.woff2","SortNum":3,"Chapters":["一","二","三"]}}""",
                    ),
                ),
            ),
        )

        val result = gateway(hub).getNovelContent(bookId = 7, sortNumber = 3)

        assertEquals("/fonts/chapter.woff2", result.fontUrl)
    }

    @Test
    fun `novel content sends convert and accepts nested text content`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"data":{"chapter":{"id":30,"bookId":7,"title":"第三章","content":{"html":"<p>正文</p>"},"sortNum":3}}}""",
                    ),
                ),
            ),
        )

        val result = gateway(hub).getNovelContent(bookId = 7, sortNumber = 3, convert = "t2s")

        assertEquals("<p>正文</p>", result.html)
        assertEquals("t2s", (hub.calls.single().second as JsonObject)["Convert"]?.jsonPrimitive?.content)
    }

    @Test
    fun `save read position uses official payload`() = runTest {
        val hub = RecordingHub(responses = ArrayDeque(listOf(envelope("{}"))))

        gateway(hub).saveReadPosition(bookId = 7, chapterId = 30, xpath = ".")

        assertEquals("SaveReadPosition", hub.calls.single().first)
        val payload = hub.calls.single().second as JsonObject
        assertEquals("7", payload["Bid"]?.jsonPrimitive?.content)
        assertEquals("30", payload["Cid"]?.jsonPrimitive?.content)
        assertEquals(".", payload["XPath"]?.jsonPrimitive?.content)
    }

    @Test
    fun `remote shelf keeps folders order and version`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    envelope(
                        """{"Data":[{"Type":"FOLDER","Id":"folder-1","Index":0,"Parents":[],"Title":"收藏"},{"Type":"BOOK","Id":7,"Index":0,"Parents":["folder-1"]}],"Ver":"20220211"}""",
                    ),
                    envelope("{}"),
                ),
            ),
        )
        val gateway = gateway(hub)

        val shelf = gateway.getShelf()
        gateway.saveShelf(shelf)

        assertEquals("GetBookShelf", hub.calls.first().first)
        assertEquals(JsonNull, hub.calls.first().second)
        assertEquals("20220211", shelf.version)
        assertEquals(listOf(ShelfRemoteItemType.FOLDER, ShelfRemoteItemType.BOOK), shelf.items.map { it.type })
        assertEquals(listOf("folder-1"), shelf.items.last().parents)
        val saved = hub.calls.last().second as JsonObject
        assertEquals("20220211", saved["ver"]?.jsonPrimitive?.content)
        assertEquals(2, (saved["data"] as JsonArray).size)
    }

    @Test
    fun `book ids are sent through the shelf batch endpoint`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(envelope("""[{"Id":7,"Title":"书名","UserName":"作者"}]""")),
            ),
        )
        val gateway = gateway(hub)

        val books = gateway.getBooksByIds(listOf(7, 7))

        assertEquals("GetBookListByIds", hub.calls.single().first)
        assertEquals(1, ((hub.calls.single().second as JsonObject)["Ids"] as JsonArray).size)
        assertEquals("书名", books.single().title)
    }

    @Test
    fun `reading history keeps novel id order and removes duplicates`() = runTest {
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(envelope("""{"Novel":[9,7,9,3],"Comic":[]}""")),
            ),
        )

        val ids = gateway(hub).getReadHistory()

        assertEquals("GetReadHistory", hub.calls.single().first)
        assertEquals(JsonNull, hub.calls.single().second)
        assertEquals(listOf(9L, 7L, 3L), ids)
    }

    @Test
    fun `authentication failure refreshes token and retries once`() = runTest {
        val store = InMemoryShelfTokenStore(ShelfTokens("old-access", "refresh"))
        val auth = LightNovelShelfAuthManager(
            api = LightNovelShelfAuthApi(
                transport = ShelfHttpTransport { _, _ ->
                    ShelfHttpResponse(200, """{"Success":true,"Response":"new-access"}""")
                },
                limiter = ShelfRateLimiter(),
                apiOrigin = "https://test.invalid",
            ),
            tokenStore = store,
        )
        val hub = RecordingHub(
            responses = ArrayDeque(
                listOf(
                    SourceException(SourceErrorKind.AUTHENTICATION, "401"),
                    envelope("""{"Page":1,"TotalPages":1,"Data":[]}"""),
                ),
            ),
        )
        val gateway = DefaultLightNovelShelfGateway(auth, hub, ShelfRateLimiter())

        gateway.search("test", 1, 20)

        assertEquals("new-access", store.read()?.accessToken)
        assertEquals(2, hub.calls.size)
        assertEquals(1, hub.resetCount)
    }

    @Test
    fun `profile preserves growth boundaries and separates growth from access level`() = runTest {
        val hub = RecordingHub(ArrayDeque(listOf(envelope(
            """{"Id":7,"UserName":"reader","Growth":{"Coin":88,"Exp":140,"Level":5,"GrowthLevel":2,"CurrentLevelExp":100,"NextLevelExp":200,"SignStreak":3,"TodaySigned":true}}""",
        ))))

        val profile = gateway(hub).getProfile()

        assertEquals(5, profile.level)
        assertEquals(2, profile.growthLevel)
        assertEquals(140L, profile.experience)
        assertEquals(100L, profile.currentLevelExp)
        assertEquals(200L, profile.nextLevelExp)
        assertTrue(profile.signedToday)
        assertTrue(!profile.maxLevel)
    }

    @Test
    fun `explicit null next threshold denotes max level but missing growth does not`() = runTest {
        val hub = RecordingHub(ArrayDeque(listOf(
            envelope("""{"Id":7,"Growth":{"Exp":9000,"GrowthLevel":6,"CurrentLevelExp":8000,"NextLevelExp":null}}"""),
            envelope("""{"Id":8}"""),
        )))
        val gateway = gateway(hub)

        val max = gateway.getProfile()
        val missing = gateway.getProfile()

        assertTrue(max.maxLevel)
        assertNull(max.nextLevelExp)
        assertNull(missing.experience)
        assertNull(missing.growthLevel)
        assertTrue(!missing.maxLevel)
    }

    @Test
    fun `sign in uses refreshed growth instead of interpreting reward as coins`() = runTest {
        val hub = RecordingHub(ArrayDeque(listOf(
            envelope("""{"Id":7,"Growth":{"Coin":88,"Exp":140,"TodaySigned":false,"SignStreak":3}}"""),
            envelope("""{"Reward":100,"CoinReward":5,"Streak":4,"Exp":240,"Level":2}"""),
            envelope("""{"Id":7,"Growth":{"Coin":93,"Exp":240,"TodaySigned":true,"SignStreak":4}}"""),
        )))

        val result = LightNovelShelfSource(gateway(hub)).claimDailyReward()

        assertEquals(5L, result.rewardAmount)
        assertEquals(100L, result.experienceAmount)
        assertEquals(93L, result.balance)
        assertEquals(4, result.streakDays)
    }

    @Test
    fun `shared iOS Android fixtures preserve author precedence without uploader fallback`() = runTest {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("lns-author-cases.json"))
        val cases = stream.bufferedReader().use { Json.parseToJsonElement(it.readText()) } as kotlinx.serialization.json.JsonArray
        for (fixture in cases) {
            val item = fixture as JsonObject
            val response = """{"Page":1,"TotalPages":1,"Data":[${item["input"]}]}"""
            val actual = gateway(RecordingHub(ArrayDeque(listOf(envelope(response)))))
                .listBooks(ShelfBookOrder.LATEST, 1, 20).items.single()
            val expected = item["author"]?.jsonPrimitive?.content?.takeUnless { it == "null" }
            assertEquals(item["name"].toString(), expected, actual.authorName)
        }
    }

    private fun gateway(hub: RecordingHub): DefaultLightNovelShelfGateway {
        val auth = LightNovelShelfAuthManager(
            api = LightNovelShelfAuthApi(
                transport = ShelfHttpTransport { _, _ -> error("unexpected auth request") },
                limiter = ShelfRateLimiter(),
                apiOrigin = "https://test.invalid",
            ),
            tokenStore = InMemoryShelfTokenStore(),
        )
        return DefaultLightNovelShelfGateway(auth, hub, ShelfRateLimiter())
    }

    private fun envelope(responseJson: String): JsonElement = Json.parseToJsonElement(
        """{"Success":true,"Response":$responseJson}""",
    )

    private fun gzipBase64(value: String): String {
        val bytes = ByteArrayOutputStream().use { output ->
            GZIPOutputStream(output).use { it.write(value.toByteArray()) }
            output.toByteArray()
        }
        return Base64.getEncoder().encodeToString(bytes)
    }

    private class RecordingHub(
        private val responses: ArrayDeque<Any>,
    ) : ShelfHubConnection {
        val calls = mutableListOf<Pair<String, JsonElement>>()
        var resetCount = 0

        override suspend fun invoke(target: String, params: JsonElement): JsonElement {
            calls += target to params
            val response = responses.removeFirst()
            if (response is Throwable) throw response
            return response as JsonElement
        }

        override fun reset() {
            resetCount += 1
        }
    }
}
