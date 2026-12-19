package inc.`fun`.joyride

import inc.`fun`.joyride.skydive.*
import android.app.*
import android.view.*
import android.widget.*
import android.text.InputType

internal fun Activity.engineDialog(saved:()->Unit):AlertDialog {
    val vault=KeyStoreConfig(this)
    val all=Engine.values()
    val panel=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL
        layoutDirection=View.LAYOUT_DIRECTION_RTL
        val p=(20*resources.displayMetrics.density).toInt()
        setPadding(p,p/2,p,p/2)
    }
    val picker=Spinner(this).apply{
        adapter=ArrayAdapter(this@engineDialog,android.R.layout.simple_spinner_dropdown_item,all)
        setSelection(vault.selected.ordinal)
    }
    val note=TextView(this).apply{textSize=16f;setPadding(0,24,0,22)}
    val model=EditText(this).apply{hint="Model ID";setSingleLine();isSaveEnabled=false;textDirection=View.TEXT_DIRECTION_LTR}
    val key=EditText(this).apply{
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        isSaveEnabled=false;setSingleLine();importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        textDirection=View.TEXT_DIRECTION_LTR
    }
    val forget=Button(this).apply{text="מחיקת המפתח השמור"}
    val status=TextView(this).apply{textSize=15f}
    for(v in listOf(picker,note,model,key,forget,status))panel.addView(v)
    val d=AlertDialog.Builder(this).setTitle("בחירת מנוע AI").setView(ScrollView(this).apply{addView(panel)})
        .setNegativeButton("ביטול",null).setPositiveButton("שמירה",null).create()
    d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    fun render(e:Engine){
        key.setText("");status.text=""
        model.visibility=if(e==Engine.SKY)View.GONE else View.VISIBLE
        model.setText(vault.model(e))
        key.visibility=if(e.cloud)View.VISIBLE else View.GONE
        key.hint=if(vault.has(e))"מפתח שמור · השאירו ריק כדי לשמור עליו" else "API key"
        forget.visibility=if(vault.has(e))View.VISIBLE else View.GONE
        note.text=when(e){
            Engine.SKY->"החיבור המקורי לחשבון ChatGPT. המיקרופון והחלון הפעיל משותפים בשיחה."
            Engine.LIVE->"שיחה רציפה עם Gemini בעברית. שמע ותמונות חלון נשלחים ל־Google. התשובות בקול של Gemini. נדרשת גישה ל־Live API."
            Engine.LOCAL->"נדרש שרת Ollama מהימן שכבר פועל בטלפון ב־127.0.0.1:11434 עם מודל ראייה מותקן. כל יישום מקומי שמאזין בכתובת זו עלול לקבל את התוכן. זיהוי הדיבור של Android עשוי להשתמש ברשת."
            else->"פקודות בעברית באמצעות זיהוי הדיבור של Android שעשוי להשתמש ברשת. המודל מקבל תמליל ותמונה לכל שלב. בחרו מודל שתומך בתמונות."+(if(e==Engine.ROUTER)" OpenRouter מעביר את התוכן לספק המודל." else "")
        }+(if(e.cloud)"\nנדרש מפתח אישי של הספק. השימוש עשוי להיות בתשלום. המפתח נשמר מוצפן במכשיר." else "")
    }
    picker.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
        override fun onItemSelected(parent:AdapterView<*>,v:View?,position:Int,id:Long)=render(all[position])
        override fun onNothingSelected(parent:AdapterView<*>) {}
    }
    forget.setOnClickListener{
        val e=all[picker.selectedItemPosition]
        if(vault.forget(e)){render(e);status.text="המפתח נמחק"}
    }
    render(vault.selected)
    d.show()
    d.getButton(-1).setOnClickListener {
        val e=all[picker.selectedItemPosition]
        val m=model.text.toString().trim()
        val k=key.text.toString().trim()
        if(!e.valid(m)){status.text="בדקו את שם המודל";return@setOnClickListener}
        if(e.cloud && k.isBlank() && !vault.has(e)){status.text="הזינו מפתח של הספק הנבחר";return@setOnClickListener}
        try {vault.save(e,m,k)}catch(_:Exception){status.text="השמירה נכשלה. בדקו את המפתח ונסו שוב";return@setOnClickListener}
        key.setText("");d.dismiss();saved()
    }
    return d
}
