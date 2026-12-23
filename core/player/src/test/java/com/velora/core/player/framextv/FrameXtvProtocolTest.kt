package com.velora.core.player.framextv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the frameXTV postMessage bridge. */
class FrameXtvProtocolTest {

    // -- command encoding ----------------------------------------------------

    @Test
    fun `encodes simple commands`() {
        assertTrue(FrameXtvProtocol.encode(FrameXtvCommand.Play).contains("\"action\":\"play\""))
        assertTrue(FrameXtvProtocol.encode(FrameXtvCommand.Pause).contains("\"action\":\"pause\""))
        assertTrue(FrameXtvProtocol.encode(FrameXtvCommand.Restart).contains("\"action\":\"restart\""))
        assertTrue(
            FrameXtvProtocol.encode(FrameXtvCommand.NextEpisode).contains("\"action\":\"nextEpisode\"")
        )
        assertTrue(FrameXtvProtocol.encode(FrameXtvCommand.GetState).contains("\"action\":\"getState\""))
    }

    @Test
    fun `always marks the sender as velora`() {
        assertTrue(FrameXtvProtocol.encode(FrameXtvCommand.Play).contains("\"source\":\"velora\""))
    }

    @Test
    fun `encodes seek commands with both value keys`() {
        val encoded = FrameXtvProtocol.encode(FrameXtvCommand.Seek(120.0))
        assertTrue(encoded.contains("\"action\":\"seek\""))
        assertTrue(encoded.contains("\"seconds\":120"))
        assertTrue(encoded.contains("\"value\":120"))

        val relative = FrameXtvProtocol.encode(FrameXtvCommand.SeekBy(-10.0))
        assertTrue(relative.contains("\"action\":\"seekBy\""))
        assertTrue(relative.contains("\"seconds\":-10"))
    }

    @Test
    fun `clamps volume into range`() {
        val encoded = FrameXtvProtocol.encode(FrameXtvCommand.SetVolume(3.5))
        assertTrue(encoded.contains("\"volume\":1"))
    }

    @Test
    fun `encodes provider subtitle and episode commands`() {
        assertTrue(
            FrameXtvProtocol.encode(FrameXtvCommand.SetProvider(FrameXtvProvider.VEGA))
                .contains("\"provider\":\"vega\"")
        )
        assertTrue(
            FrameXtvProtocol.encode(FrameXtvCommand.SetSubtitle("am"))
                .contains("\"language\":\"am\"")
        )
        assertTrue(
            FrameXtvProtocol.encode(FrameXtvCommand.SetSubtitle(null))
                .contains("\"language\":\"off\"")
        )
        val episode = FrameXtvProtocol.encode(FrameXtvCommand.SetEpisode(2, 3))
        assertTrue(episode.contains("\"season\":2"))
        assertTrue(episode.contains("\"episode\":3"))
    }

    // -- event decoding ------------------------------------------------------

    @Test
    fun `decodes prefixed event names`() {
        assertTrue(FrameXtvProtocol.decode("""{"type":"frameXTV:ready"}""") is FrameXtvEvent.Ready)
        assertTrue(FrameXtvProtocol.decode("""{"type":"frameXTV:play"}""") is FrameXtvEvent.Playing)
        assertTrue(FrameXtvProtocol.decode("""{"type":"frameXTV:pause"}""") is FrameXtvEvent.Paused)
        assertTrue(FrameXtvProtocol.decode("""{"type":"frameXTV:ended"}""") is FrameXtvEvent.Ended)
    }

    @Test
    fun `decodes bare event names and the event key`() {
        assertTrue(FrameXtvProtocol.decode("""{"type":"ready"}""") is FrameXtvEvent.Ready)
        assertTrue(FrameXtvProtocol.decode("""{"event":"pause"}""") is FrameXtvEvent.Paused)
        assertTrue(FrameXtvProtocol.decode("""{"action":"play"}""") is FrameXtvEvent.Playing)
    }

    @Test
    fun `decodes progress from several key spellings`() {
        val fromPosition = FrameXtvProtocol
            .decode("""{"type":"frameXTV:progress","position":12.5,"duration":100}""")
        assertTrue(fromPosition is FrameXtvEvent.Progress)
        fromPosition as FrameXtvEvent.Progress
        assertEquals(12.5, fromPosition.positionSeconds, 0.001)
        assertEquals(100.0, fromPosition.durationSeconds!!, 0.001)

        val fromCurrentTime = FrameXtvProtocol
            .decode("""{"type":"progress","currentTime":42}""") as FrameXtvEvent.Progress
        assertEquals(42.0, fromCurrentTime.positionSeconds, 0.001)
    }

    @Test
    fun `decodes events wrapped in a data object`() {
        val event = FrameXtvProtocol.decode("""{"data":{"type":"frameXTV:ended"}}""")
        assertTrue(event is FrameXtvEvent.Ended)
    }

    @Test
    fun `decodes episode change`() {
        val event = FrameXtvProtocol
            .decode("""{"type":"frameXTV:episodechange","season":2,"episode":4}""")
        assertTrue(event is FrameXtvEvent.EpisodeChange)
        event as FrameXtvEvent.EpisodeChange
        assertEquals(2, event.season)
        assertEquals(4, event.episode)
    }

    @Test
    fun `decodes the host watchdog timeout`() {
        assertTrue(FrameXtvProtocol.decode("""{"type":"velora:timeout"}""") is FrameXtvEvent.TimedOut)
    }

    @Test
    fun `never throws on hostile or malformed payloads`() {
        assertTrue(FrameXtvProtocol.decode(null) is FrameXtvEvent.Unknown)
        assertTrue(FrameXtvProtocol.decode("") is FrameXtvEvent.Unknown)
        assertTrue(FrameXtvProtocol.decode("not json at all") is FrameXtvEvent.Unknown)
        assertTrue(FrameXtvProtocol.decode("[1,2,3]") is FrameXtvEvent.Unknown)
        assertTrue(FrameXtvProtocol.decode("""{"type":"something-new"}""") is FrameXtvEvent.Unknown)
    }
}
