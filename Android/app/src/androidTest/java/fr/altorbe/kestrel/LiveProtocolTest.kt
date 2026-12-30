package fr.altorbe.kestrel

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LiveProtocolTest {
    @Test fun contextConfig() {
        val config=SpeechContext.forApp(AppSearch.REDDIT,"Reddit").configuration()
        val input=JSONObject(config).getJSONObject("session").getJSONObject("audio").getJSONObject("input")
        val transcription=input.getJSONObject("transcription")
        assertEquals("gpt-live-transcribe",transcription.getString("model"))
        assertEquals(24000,input.getJSONObject("format").getInt("rate"))
        assertTrue(input.isNull("turn_detection"))
        assertEquals("fr",transcription.getJSONArray("languages").getString(0))
        assertTrue(transcription.getString("prompt").contains("Reddit"))
        assertTrue(transcription.getJSONArray("keywords").toString().contains("subreddit"))
        assertFalse(config.contains(AppSearch.REDDIT))
    }
    @Test fun onlyCommittedFinalIsUsable() {
        val events=TranscriptionEvents()
        val complete=JSONObject().put("type","conversation.item.input_audio_transcription.completed")
            .put("item_id","item1").put("content_index",0).put("transcript","Ouvre la calculatrice.")
        assertNull(events.final(JSONObject().put("type","conversation.item.input_audio_transcription.delta").put("delta","Ouvre")))
        assertTrue(runCatching { events.final(complete) }.isFailure)
        events.final(JSONObject().put("type","input_audio_buffer.committed").put("item_id","item1"))
        assertTrue(runCatching { events.final(JSONObject(complete.toString()).put("item_id","item2")) }.isFailure)
        assertEquals("Ouvre la calculatrice.",events.final(complete))
        assertTrue(runCatching { events.final(JSONObject().put("type","error")) }.isFailure)
    }
}
