package inc.`fun`.joyride.skydive
import android.content.Context
import android.util.Base64
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore

internal class KeyStoreConfig(context:Context) {
    private val p=context.getSharedPreferences("joy_engines",0)
    val selected get()=Engine.valueOf(p.getString("provider","SKY")!!)
    private fun slot(e:Engine)="key."+e.name
    fun has(e:Engine)=p.contains(slot(e))
    fun model(e:Engine)=p.getString("model."+e.name,e.defaultModel)!!
    private fun cipher(e:Engine,iv:ByteArray?):Cipher {
        val alias="joy.secret."+e.name
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        val key=store.getKey(alias,null) as? SecretKey ?: run {
            require(iv==null)
            KeyGenerator.getInstance("AES","AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
                generateKey()
            }
        }
        return Cipher.getInstance("AES/GCM/NoPadding").apply{
            if(iv==null)init(Cipher.ENCRYPT_MODE,key) else init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,iv))
        }
    }
    fun read(e:Engine=selected):Access {
        val token=if(!e.cloud)"" else {
            val b=Base64.decode(p.getString(slot(e),"")!!,Base64.NO_WRAP)
            require(b.size>28)
            cipher(e,b.copyOfRange(0,12)).doFinal(b,12,b.size-12).decodeToString()
        }
        return Access(e,model(e),token)
    }
    fun forget(e:Engine)=p.edit().remove(slot(e)).commit()
    fun save(e:Engine,m:String,k:String) {
        require(e.valid(m))
        val edit=p.edit()
        if(e.cloud && k.isNotBlank()){
            require(k.length<=2048 && k.all{it.code in 33..126})
            val c=cipher(e,null)
            check(c.iv.size==12)
            edit.putString(slot(e),Base64.encodeToString(c.iv+c.doFinal(k.toByteArray()),Base64.NO_WRAP))
        } else if(e.cloud) read(e)
        check(edit.putString("provider",e.name).putString("model."+e.name,m).commit())
    }
}
