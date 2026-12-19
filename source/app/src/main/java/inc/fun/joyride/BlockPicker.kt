package inc.`fun`.joyride

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.*
import android.util.LruCache
import android.view.*
import android.widget.*
import java.util.concurrent.Executors

internal class BlockPicker(private val c:Context):LinearLayout(c){
    private fun px(n:Int)=(n*resources.displayMetrics.density).toInt()
    val selected=GuardList.blocked(c).toMutableSet()
    val search=EditText(c)
    val list=ListView(c)
    private val counter=TextView(c)
    private val all=GuardList.apps(c)
    private var visible=all
    private val cache=LruCache<String,Drawable.ConstantState>(64)
    private val loader=Executors.newSingleThreadExecutor()
    private val pm=c.packageManager
    @Volatile private var closed=false
    private inner class Row:LinearLayout(c){
        val icon=ImageView(context)
        val label=TextView(context)
        val pkg=TextView(context)
        val box=CheckBox(context)
        @Volatile var bound=""
        init{
            gravity=Gravity.CENTER_VERTICAL
            setPadding(px(4),px(8),px(4),px(8))
            addView(icon,px(40),px(40))
            val names=LinearLayout(context).apply{
                orientation=VERTICAL;setPadding(px(10),0,px(10),0)
                label.textSize=16f;label.maxLines=2;label.ellipsize=TextUtils.TruncateAt.END
                pkg.textSize=12f;pkg.alpha=.73f;pkg.setSingleLine();pkg.ellipsize=TextUtils.TruncateAt.MIDDLE
                pkg.textDirection=View.TEXT_DIRECTION_LTR
                addView(label,LayoutParams(-1,-2));addView(pkg,LayoutParams(-1,-2))
            }
            addView(names,LayoutParams(0,-2,1f))
            box.isClickable=false;box.isFocusable=false
            box.importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(box)
        }
        fun bind(item:Pair<String,String>){
            val (id,name)=item
            bound=id; label.text=name;pkg.text=id;box.isChecked=id in selected
            contentDescription=name+if(box.isChecked)" · חסומה" else " · פתוחה"
            val hit=cache.get(id)
            icon.setImageDrawable(hit?.newDrawable(resources)?:pm.defaultActivityIcon)
            if(hit==null&&!closed)loader.execute{
                if(closed||bound!=id)return@execute
                val image=runCatching{pm.getApplicationIcon(id)}.getOrNull()?:return@execute
                image.constantState?.let{cache.put(id,it)}
                if(!closed)post{if(!closed&&bound==id)icon.setImageDrawable(image)}
            }
        }
    }
    private val rows=object:BaseAdapter(){
        override fun getCount()=visible.size
        override fun getItem(i:Int)=visible[i]
        override fun getItemId(i:Int)=i.toLong()
        override fun getView(i:Int,old:View?,parent:ViewGroup)=(old as? Row?:Row()).apply{bind(getItem(i))}
    }
    private fun summary(){
        counter.text=(if(visible.isEmpty())"לא נמצאו אפליקציות" else "מוצגות ${visible.size}")+"   ·   חסומות ${selected.size}"
    }
    init{
        orientation=VERTICAL;layoutDirection=LAYOUT_DIRECTION_RTL
        setPadding(px(16),px(4),px(16),0)
        isFocusableInTouchMode=true;requestFocus()
        search.hint="חיפוש לפי שם או מזהה אפליקציה"
        search.setSingleLine();search.textSize=16f;search.isSaveEnabled=false
        search.imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        addView(search,LayoutParams(-1,-2))
        counter.setPadding(px(4),px(6),px(4),px(6))
        addView(counter,LayoutParams(-1,-2))
        list.adapter=rows
        list.setOnItemClickListener{_,_,index,_->
            val id=visible[index].first
            if(!selected.add(id))selected.remove(id)
            summary();rows.notifyDataSetChanged()
        }
        search.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){
                val query=s.toString().trim()
                visible=all.filter{it.first.contains(query,true)||it.second.contains(query,true)}
                rows.notifyDataSetChanged();list.setSelection(0);summary()
            }
            override fun afterTextChanged(s:Editable?){}
        })
        list.isTextFilterEnabled=false
        addView(list,LayoutParams(-1,minOf(px(410),resources.displayMetrics.heightPixels/2)))
        summary()
    }
    fun close(){closed=true;loader.shutdownNow();cache.evictAll()}
}
