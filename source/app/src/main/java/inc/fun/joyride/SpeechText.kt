package inc.`fun`.joyride

internal object SpeechText {
    private val digits="אפס אחת שתיים שלוש ארבע חמש שש שבע שמונה תשע".split(" ")
    private val tens="אפס עשר עשרים שלושים ארבעים חמישים שישים שבעים שמונים תשעים".split(" ")
    private val latin="איי בי סי די אי אף ג׳י אייץ׳ איי ג׳יי קיי אל אם אן או פי קיו אר אס טי יו וי דאבליו אקס וואי זד".split(" ")
    private val names=mapOf("waze" to "וייז","telegram" to "טלגרם","whatsapp" to "וואטסאפ","youtube" to "יוטיוב","google" to "גוגל","maps" to "מפות","chrome" to "כרום","ynet" to "וואי נט","calculator" to "מחשבון","joy" to "ג׳וי","gmail" to "ג׳ימייל")
    private fun number(s:String):String{
        if(s.length>2 || s.startsWith("0"))return s.map{digits[it-'0']}.joinToString(" ")
        val n=s.toInt()
        return when{
            n<10->digits[n]
            n==10->"עשר"
            n==12->"שתים עשרה"
            n<20->digits[n%10]+" עשרה"
            n%10==0->tens[n/10]
            else->tens[n/10]+" ו"+digits[n%10]
        }
    }
    fun parts(raw:String):List<String>{
        val s=raw.take(4000).lowercase().replace(Regex("[a-z]+")){m->
            " "+(names[m.value]?:m.value.map{latin[it-'a']}.joinToString(" "))+" "
        }.replace(Regex("[0-9]+")){" "+number(it.value)+" "}.replace("׳","'").replace(Regex("[\u0591-\u05bd\u05bf-\u05c7]"),"")
        val out=mutableListOf<String>()
        for(sentence in s.split(Regex("[.!?;\n]+"))){
            var part=""
            for(word in sentence.split(Regex("[^א-ת']+")).filter{it.any{ch->ch in 'א'..'ת'}}.flatMap{it.chunked(85)}){
                if(part.length+word.length>90){out.add(part);part=""}
                part=if(part.isEmpty())word else "$part $word"
            }
            if(part.isNotEmpty())out.add(part)
        }
        return out
    }
}
