package com.jestk.browser.engine.adblock

import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeEngineHandleTest {
    private class FakeApi(private val handle: Long = 7L) : NativeApi {
        val destroyed = AtomicInteger()
        val resources = mutableListOf<String>()
        var enterCheck: CountDownLatch? = null
        var releaseCheck: CountDownLatch? = null
        val checkedTypes = mutableListOf<Int>()

        val created = mutableListOf<Pair<String, Boolean>>()

        override fun createFromListFiles(paths: Array<String>, trusted: BooleanArray): Long {
            created += paths.asList().zip(trusted.toList())
            return handle
        }
        val savedTo = mutableListOf<String>()
        override fun createFromSerializedFile(path: String) = handle
        override fun serializeToFile(handle: Long, path: String): Boolean {
            savedTo += path
            return true
        }
        override fun useResources(handle: Long, resourcesJson: String): Boolean {
            resources += resourcesJson
            return true
        }
        override fun checkRequest(handle: Long, url: String, sourceUrl: String, type: Int): Int {
            synchronized(checkedTypes) { checkedTypes += type }
            enterCheck?.countDown()
            releaseCheck?.await(5, TimeUnit.SECONDS)
            return 1
        }
        override fun checkRequestRedirect(handle: Long, url: String, sourceUrl: String, type: Int): String {
            synchronized(checkedTypes) { checkedTypes += type }
            return "data:x"
        }
        override fun urlCosmeticResources(handle: Long, url: String) = """{"hide":[".a"]}"""
        override fun hiddenClassIdSelectors(
            handle: Long,
            classes: Array<String>,
            ids: Array<String>,
            exceptions: Array<String>,
        ) = arrayOf(".a")
        override fun destroy(handle: Long) {
            destroyed.incrementAndGet()
        }
    }

    private val lists = listOf(ListFile(File("a"), trusted = false), ListFile(File("b"), trusted = true))

    @Test fun listsAreCompiledWithTheirTrust() {
        val api = FakeApi()
        NativeEngineHandle.fromListFiles(lists, null, api)
        assertEquals(listOf("a" to false, "b" to true), api.created)
    }

    @Test fun zeroHandleReturnsNull() {
        assertNull(NativeEngineHandle.fromListFiles(lists, null, FakeApi(0L)))
        assertNull(NativeEngineHandle.fromSerializedFile("blob.bin", null, FakeApi(0L)))
    }

    @Test fun resourcesAreInstalled() {
        val api = FakeApi()
        NativeEngineHandle.fromListFiles(lists, "[]", api)!!
        assertEquals(listOf("[]"), api.resources)
    }

    @Test fun theExceptionCheckIsABitAboveTheTypeCode() {
        val api = FakeApi()
        val matcher = NativeContentMatcher(NativeEngineHandle.fromListFiles(lists, null, api)!!)
        matcher.check("u", "s", RequestType.SCRIPT)
        matcher.check("u", "s", RequestType.SCRIPT, alwaysReportException = true)
        assertEquals(listOf(5, 0x105), api.checkedTypes)
    }

    @Test fun theMethodIsABitAboveTheTypeCode() {
        val api = FakeApi()
        val matcher = NativeContentMatcher(NativeEngineHandle.fromListFiles(lists, null, api)!!)
        fun codes(vararg methods: String): List<Int> {
            api.checkedTypes.clear()
            methods.forEach { matcher.check("u", "s", RequestType.XMLHTTPREQUEST, method = it) }
            return api.checkedTypes.toList()
        }
        assertEquals(listOf(8, 0x208, 0x408), codes("GET", "POST", "HEAD"))
        assertEquals("the rest is checked as a GET", listOf(8, 8, 8, 8), codes("", "PUT", "OPTIONS", "x"))
        matcher.check("u", "s", RequestType.XMLHTTPREQUEST, alwaysReportException = true, method = "POST")
        matcher.redirectFor("u", "s", RequestType.XMLHTTPREQUEST, "HEAD")
        assertEquals(listOf(0x308, 0x408), api.checkedTypes.takeLast(2))
    }

    @Test fun openHandleDelegates() {
        val api = FakeApi()
        val h = NativeEngineHandle.fromListFiles(lists, null, api)!!
        assertTrue(h.check("u", "s", RequestType.SCRIPT).shouldBlock)
        assertEquals("data:x", h.redirectFor("u", "s", RequestType.SCRIPT))
        assertEquals(listOf(".a"), h.cosmeticResources("u").hideSelectors)
        assertEquals(listOf(".a"), h.hiddenClassIdSelectors(listOf("a"), emptyList(), emptySet()))
        assertTrue(h.serializeToFile("out.bin"))
        assertEquals(listOf("out.bin"), api.savedTo)
    }

    @Test fun callsAfterCloseReturnSafeValues() {
        val h = NativeEngineHandle.fromListFiles(lists, null, FakeApi())!!
        h.close()
        assertFalse(h.isOpen)
        assertEquals(MatchResult.ALLOW, h.check("u", "s", RequestType.OTHER))
        assertNull(h.redirectFor("u", "s", RequestType.OTHER))
        assertEquals(CosmeticResources.EMPTY, h.cosmeticResources("u"))
        assertTrue(h.hiddenClassIdSelectors(listOf("a"), emptyList(), emptySet()).isEmpty())
        assertFalse(h.serializeToFile("late.bin"))
    }

    @Test fun doubleCloseDestroysOnce() {
        val api = FakeApi()
        val h = NativeEngineHandle.fromListFiles(lists, null, api)!!
        h.close()
        h.close()
        assertEquals(1, api.destroyed.get())
    }

    @Test fun closeWaitsForInFlightRead() {
        val api = FakeApi().apply {
            enterCheck = CountDownLatch(1)
            releaseCheck = CountDownLatch(1)
        }
        val h = NativeEngineHandle.fromListFiles(lists, null, api)!!
        val reader = Thread { h.check("u", "s", RequestType.SCRIPT) }.also { it.start() }
        assertTrue(api.enterCheck!!.await(5, TimeUnit.SECONDS))
        val closed = AtomicBoolean(false)
        val closer = Thread {
            h.close()
            closed.set(true)
        }.also { it.start() }
        Thread.sleep(150)
        assertFalse("close must wait for the reader", closed.get())
        assertEquals(0, api.destroyed.get())
        api.releaseCheck!!.countDown()
        reader.join(5000)
        closer.join(5000)
        assertTrue(closed.get())
        assertEquals(1, api.destroyed.get())
    }
}
