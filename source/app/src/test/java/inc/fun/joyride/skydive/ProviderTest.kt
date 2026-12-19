package inc.`fun`.joyride.skydive

import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class ProviderTest {
    private fun build(e:Engine)=Providers.build(Access(e,e.defaultModel,"testkey"),"prompt","aW1n")
    @Test fun gemini(){
        val r=build(Engine.GEMINI)
        assertEquals("testkey",r.headers["x-goog-api-key"])
        assertTrue(r.body.toString().contains("inlineData"))
        assertEquals("yes",Providers.decode(Engine.GEMINI,JSONObject("""{"candidates":[{"content":{"parts":[{"thought":true,"text":"x"},{"text":"yes"}]}}]}""")))
    }
    @Test fun claude(){
        val r=build(Engine.CLAUDE)
        assertEquals("testkey",r.headers["x-api-key"])
        assertTrue(r.body.toString().contains("base64"))
        assertEquals("yes",Providers.decode(Engine.CLAUDE,JSONObject("""{"content":[{"type":"text","text":"yes"}]}""")))
    }
    @Test fun router(){
        val r=build(Engine.ROUTER)
        assertEquals("Bearer testkey",r.headers["Authorization"])
        assertTrue(r.body.toString().contains("image_url"))
        assertEquals("yes",Providers.decode(Engine.ROUTER,JSONObject("""{"choices":[{"message":{"content":"yes"}}]}""")))
    }
    @Test fun localNoKey(){
        val r=build(Engine.LOCAL)
        assertTrue(r.headers.isEmpty())
        assertEquals("http://127.0.0.1:11434/v1/chat/completions",r.address)
    }
    @Test fun noLeaks(){
        for(e in listOf(Engine.GEMINI,Engine.CLAUDE,Engine.ROUTER,Engine.LOCAL)){
            val r=build(e)
            assertFalse(r.address.contains("testkey"))
            assertFalse(r.body.toString().contains("testkey"))
        }
        assertFalse(Engine.GEMINI.valid("../../bad?key=test"))
        assertTrue(runCatching{build(Engine.LIVE)}.isFailure)
        assertTrue(runCatching{build(Engine.SKY)}.isFailure)
    }
    @Test fun live(){
        val config=LiveProtocol.setup("gemini-live-1","Kore").getJSONObject("setup")
        assertTrue(config.has("outputAudioTranscription"))
        assertEquals("phone",config.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations").getJSONObject(0).getString("name"))
        assertEquals("Kore",config.getJSONObject("generationConfig").getJSONObject("speechConfig").getJSONObject("voiceConfig").getJSONObject("prebuiltVoiceConfig").getString("voiceName"))
        assertEquals("abc",LiveProtocol.response("abc",JSONObject()).getJSONObject("toolResponse").getJSONArray("functionResponses").getJSONObject(0).getString("id"))
        assertEquals("audio/pcm;rate=16000",LiveProtocol.media("audio","audio/pcm;rate=16000","AA==").getJSONObject("realtimeInput").getJSONObject("audio").getString("mimeType"))
    }
    @Test fun plans(){
        for(t in listOf("""{"action":"tap","x":0,"y":999}""","""{"action":"done","text":"סיימתי"}""","""{"action":"open","text":"Waze"}""","""{"action":"back"}"""))
            assertTrue(Plan.parse(t).has("action"))
        for(t in listOf("""{"action":"tap","x":0,"y":1000}""","""{"action":"tap","x":-1,"y":1}""","""{"action":"run"}""","""{"action":"type"}""","""{"action":"back"}{}""","""{"action":"swipe","x":10,"y":2}"""))
            assertTrue(runCatching{Plan.parse(t)}.isFailure)
    }
    @Test fun rejectTruncated(){
        assertTrue(runCatching{Providers.decode(Engine.ROUTER,JSONObject("""{"choices":[{"finish_reason":"length","message":{"content":"yes"}}]}"""))}.isFailure)
    }
}
