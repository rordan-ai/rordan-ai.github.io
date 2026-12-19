package inc.`fun`.joyride.skydive

import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.Proxy

internal enum class Engine(val title:String,val defaultModel:String) {
    SKY("ChatGPT · Skydive",""),
    LIVE("Gemini Live · שיחה קולית","gemini-live-1"),
    GEMINI("Google Gemini","gemini-3.8-flash"),
    CLAUDE("Anthropic Claude","claude-sonnet-5-5"),
    ROUTER("OpenRouter","google/gemini-3.8-flash"),
    LOCAL("Ollama · במכשיר","gemma3:4b");
    val cloud get() = this != LOCAL && this != SKY
    fun valid(s:String) = this==SKY || s.matches(Regex(if(this==GEMINI || this==LIVE) "[a-zA-Z0-9_-][a-zA-Z0-9._-]{0,119}" else "[A-Za-z0-9][A-Za-z0-9_./:-]{0,149}"))
    override fun toString()=title
}
internal class Access(val engine:Engine,val model:String,val key:String)
internal class ProviderFailure(val reason:String):Exception()
private fun obj(vararg pairs:Pair<String,Any>)=JSONObject(mapOf(*pairs))
private fun arr(vararg parts:Any)=JSONArray(parts.toList())
internal class Request(val address:String,val headers:Map<String,String>,val body:JSONObject)
internal object Providers {
    fun build(c:Access,text:String,image:String?):Request {
        require(c.engine.valid(c.model))
        if(c.engine.cloud)require(c.key.isNotBlank() && c.key.all{it.code in 33..126})
        val parts=arr(obj("text" to text))
        if(c.engine==Engine.GEMINI) {
            if(image!=null)parts.put(obj("inlineData" to obj("mimeType" to "image/jpeg","data" to image)))
            return Request("https://generativelanguage.googleapis.com/v1beta/models/"+c.model+":generateContent",
                mapOf("x-goog-api-key" to c.key),obj("contents" to arr(obj("role" to "user","parts" to parts)),
                "generationConfig" to obj("responseMimeType" to "application/json")))
        }
        require(c.engine!=Engine.SKY && c.engine!=Engine.LIVE)
        val claude=c.engine==Engine.CLAUDE
        val local=c.engine==Engine.LOCAL
        parts.getJSONObject(0).put("type","text")
        if(image!=null)parts.put(if(claude)obj("type" to "image","source" to obj("type" to "base64","media_type" to "image/jpeg","data" to image))
            else obj("type" to "image_url","image_url" to obj("url" to "data:image/jpeg;base64,$image")))
        val body=obj("model" to c.model,"messages" to arr(obj("role" to "user","content" to parts)))
        return when {
            claude -> Request("https://api.anthropic.com/v1/messages",mapOf("x-api-key" to c.key,"anthropic-version" to "2023-06-01"),body.put("max_tokens",1024))
            local -> Request("http://127.0.0.1:11434/v1/chat/completions",emptyMap(),body.put("stream",false))
            else -> Request("https://openrouter.ai/api/v1/chat/completions",mapOf("Authorization" to "Bearer "+c.key),body)
        }
    }
    fun decode(e:Engine,j:JSONObject):String {
        fun blocks(a:JSONArray)= (0 until a.length()).map{a.getJSONObject(it)}.filter{!it.optBoolean("thought")&&it.has("text")}.joinToString(""){it.getString("text")}
        return when(e){
            Engine.GEMINI -> {
                val item=j.getJSONArray("candidates").getJSONObject(0)
                require(item.optString("finishReason","STOP")=="STOP")
                blocks(item.getJSONObject("content").getJSONArray("parts"))
            }
            Engine.CLAUDE -> {
                require(j.optString("stop_reason","end_turn")=="end_turn")
                blocks(j.getJSONArray("content"))
            }
            Engine.ROUTER,Engine.LOCAL -> {
                val item=j.getJSONArray("choices").getJSONObject(0)
                require(item.optString("finish_reason","stop")=="stop")
                item.getJSONObject("message").getString("content")
            }
            else -> error("Skydive")
        }.trim()
    }
    fun ask(c:Access,text:String,image:String?,alive:()->Boolean={true}):String {
        val req=build(c,text,image)
        val url=URL(req.address)
        val h=(if(c.engine==Engine.LOCAL)url.openConnection(Proxy.NO_PROXY) else url.openConnection()) as HttpURLConnection
        try {
            h.instanceFollowRedirects=false
            h.useCaches=false
            h.connectTimeout=9000
            h.readTimeout=35000
            h.requestMethod="POST"
            h.setRequestProperty("Content-Type","application/json")
            req.headers.forEach{(k,v)->h.setRequestProperty(k,v)}
            val data=req.body.toString().toByteArray()
            h.doOutput=true
            h.setFixedLengthStreamingMode(data.size)
            if(!alive())throw java.util.concurrent.CancellationException()
            h.outputStream.use{if(alive())it.write(data)}
            val code=h.responseCode
            if(code !in 200..299)throw ProviderFailure(when(code){
                401,403->"בדקו את המפתח והרשאות הגישה"
                402,429->"בדקו יתרה ומכסת שימוש"
                400,404->"בדקו את שם המודל ותמיכתו בתמונות"
                else->"שגיאת ספק $code"
            })
            val raw=h.inputStream.bufferedReader().use{r->
                val buf=CharArray(4096)
                val out=StringBuilder()
                while(true){val n=r.read(buf);if(n<0)break;out.append(buf,0,n);require(out.length<=512000)}
                out.toString()
            }
            return decode(c.engine,JSONObject(raw))
        } finally { h.disconnect() }
    }
}
internal object Plan {
    fun parse(raw:String):JSONObject {
        val s=raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        require(s.length<=4096 && s.startsWith("{") && s.endsWith("}"))
        val tok=org.json.JSONTokener(s)
        val j=tok.nextValue() as JSONObject
        require(tok.nextClean().code==0)
        fun coord(k:String){val n=j.get(k);require(n is Int && n in 0..999)}
        fun str(k:String){val t=j.get(k);require(t is String && t.isNotBlank() && t.length<=1000)}
        when(j.getString("action")){
            "tap"->{coord("x");coord("y")}
            "swipe"->{coord("x");coord("y");coord("to_x");coord("to_y")}
            "type","done","open"->str("text")
            "back"->Unit
            else->error("unsupported")
        }
        return j
    }
}
