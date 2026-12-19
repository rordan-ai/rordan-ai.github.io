package inc.`fun`.joyride
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import android.content.*
import android.os.Looper
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class GuardUITest {
 private fun findPicker(v:android.view.View):BlockPicker? {
  if(v is BlockPicker)return v
  if(v is android.view.ViewGroup) for(i in 0 until v.childCount)findPicker(v.getChildAt(i))?.let{return it}
  return null
 }
 @Test fun firstRun(){
  val c=Robolectric.buildActivity(MainActivity::class.java).setup()
  val h=c.get()
  Shadows.shadowOf(Looper.getMainLooper()).idle()
  Assert.assertFalse(GuardList.reviewed(h))
  Assert.assertTrue(GuardList.blocked(h).isEmpty())
  GuardList.save(h,setOf("test.bank","test.shop"))
  val edit=MainActivity::class.java.getDeclaredMethod("editBlocks",Boolean::class.javaPrimitiveType)
  edit.isAccessible=true
  edit.invoke(h,false)
  val d=ShadowAlertDialog.getLatestAlertDialog()
  Assert.assertTrue(d.isShowing)
  val picker=d.window!!.decorView.let{findPicker(it)}!!
  picker.search.setText("BANK")
  val list=picker.list
  Assert.assertEquals(1,list.adapter.count)
  val item=list.adapter.getView(0,null,list) as android.view.ViewGroup
  Assert.assertNotNull((item.getChildAt(0) as android.widget.ImageView).drawable)
  Assert.assertTrue((item.getChildAt(2) as android.widget.CheckBox).isChecked)
  list.performItemClick(item,0,0L)
  picker.search.setText("shop")
  Assert.assertEquals(1,list.adapter.count)
  Assert.assertTrue(picker.selected.contains("test.shop"))
  picker.search.setText("unknown-no-matches")
  Assert.assertEquals(0,list.adapter.count)
  picker.search.setText("")
  Assert.assertFalse(picker.selected.contains("test.bank"))
  Assert.assertTrue(picker.selected.contains("test.shop"))
  d.getButton(-1).performClick()
  Shadows.shadowOf(Looper.getMainLooper()).idle()
  Assert.assertTrue(GuardList.reviewed(h))
  Assert.assertEquals(setOf("test.shop"),GuardList.blocked(h))
  c.pause().stop().destroy()
 }
}
