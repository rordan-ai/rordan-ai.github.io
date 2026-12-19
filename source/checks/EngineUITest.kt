package inc.`fun`.joyride
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import android.os.Looper
import android.widget.*
import android.view.*
import inc.`fun`.joyride.skydive.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class EngineUITest {
 private fun flatten(v:View):List<View> = listOf(v) + if(v is ViewGroup)(0 until v.childCount).flatMap{flatten(v.getChildAt(it))} else emptyList()
 @Test fun engines() {
    val c=Robolectric.buildActivity(MainActivity::class.java).setup()
    val h=c.get()
    fun idle(){Shadows.shadowOf(Looper.getMainLooper()).idle()}
    idle()
    val vault=KeyStoreConfig(h)
    Assert.assertEquals(Engine.SKY,vault.selected)
    val show=MainActivity::class.java.getDeclaredMethod("chooseEngine").apply{isAccessible=true}
    show.invoke(h);idle()
    val d=ShadowAlertDialog.getLatestAlertDialog()
    val picker=flatten(d.window!!.decorView).filterIsInstance<Spinner>().single()
    Assert.assertEquals(6,picker.count)
    picker.setSelection(Engine.LIVE.ordinal);idle()
    d.getButton(-1).performClick();idle()
    Assert.assertTrue(d.isShowing)
    Assert.assertEquals(Engine.SKY,vault.selected)
    picker.setSelection(Engine.LOCAL.ordinal);idle()
    d.getButton(-1).performClick();idle()
    Assert.assertEquals(Engine.LOCAL,vault.selected)
    Assert.assertFalse(d.isShowing)
    Assert.assertEquals("",vault.read().key)
    c.pause().stop().destroy()
 }
 @Test fun shortcutAloneIsNotAService(){
    val c=Robolectric.buildActivity(MainActivity::class.java).setup()
    val h=c.get()
    val state=MainActivity::class.java.getDeclaredMethod("serviceStatus").apply{isAccessible=true}
    val service=android.content.ComponentName(h,SkydiveWindows::class.java)
    val resolver=h.contentResolver
    android.provider.Settings.Secure.putString(resolver,"accessibility_button_targets",service.flattenToString())
    Assert.assertTrue(state.invoke(h).toString().contains("כבוי"))
    android.provider.Settings.Secure.putString(resolver,android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,service.flattenToString())
    Assert.assertTrue(state.invoke(h).toString().contains("ממתין"))
    c.pause().stop().destroy()
 }
 @Test fun voices(){
    val c=Robolectric.buildActivity(MainActivity::class.java).setup()
    val h=c.get()
    val show=MainActivity::class.java.getDeclaredMethod("feedbackSettings").apply{isAccessible=true}
    show.invoke(h)
    val d=ShadowAlertDialog.getLatestAlertDialog()
    val views=flatten(d.window!!.decorView)
    val picker=views.filterIsInstance<Spinner>().single()
    Assert.assertEquals(7,picker.count)
    picker.setSelection(1)
    views.filterIsInstance<CheckBox>().single{it.text.startsWith("השתקת תשובות קוליות")}.isChecked=true
    d.getButton(-1).performClick()
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    val p=h.getSharedPreferences("setup",0)
    Assert.assertEquals("Puck",p.getString("liveVoice",""))
    Assert.assertTrue(p.getBoolean("muteLive",false))
    Assert.assertFalse(p.getBoolean("spoken66",true))
    c.pause().stop().destroy()
 }
}
