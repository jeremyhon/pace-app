package app.pace.training

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.runtime.*
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.time.*
import java.security.MessageDigest
import org.json.*
import kotlinx.coroutines.*

fun today()=LocalDate.now(ZoneId.of("Asia/Singapore")).toString()
fun JSONObject.array(key:String)=optJSONArray(key)?:JSONArray().also{put(key,it)}
fun JSONObject.copy()=JSONObject(toString())
object Log {
    lateinit var root:File
    var version by mutableIntStateOf(0)
    var status by mutableStateOf("On device")
    var busy by mutableStateOf(false)
    var origin by mutableStateOf("")
    var plans by mutableStateOf(JSONObject())
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private var pending:Job?=null
    fun init(c:Context){
        if(::root.isInitialized)return
        root=c.filesDir
        origin=File(root,"site").takeIf{it.exists()}?.readText().orEmpty()
        File(root,"plans").takeIf{it.exists()}?.let{plans=JSONObject(it.readText())}
    }
    fun connect(url:String,p:JSONObject){
        if(origin.isNotEmpty()&&url!=origin)return
        origin=url
        File(root,"site").writeText(url)
        plans=p
        File(root,"plans").writeText(p.toString())
        sync()
    }
    fun dates()=root.list().orEmpty().filter{it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))}.sortedDescending()
    fun day(d:String):JSONObject{
        require(LocalDate.parse(d).toString()==d)
        return File(root,d).takeIf{it.exists()}?.let{JSONObject(it.readText())}
            ?: JSONObject().put("date",d).put("steps",JSONArray()).put("meals",JSONArray())
    }
    fun write(v:JSONObject){
        val d=LocalDate.parse(v.getString("date")).toString()
        val tmp=File(root,"pending")
        tmp.writeText(v.toString())
        check(tmp.renameTo(File(root,d)))
        version++
    }
    fun edit(d:String,change:(JSONObject)->Unit){
        val v=day(d)
        change(v)
        write(v.put("dirty",true))
        status="Saved on device"
        pending?.cancel()
        pending=scope.launch{delay(1600);sync()}
    }
    fun photo(key:String):File{
        require(key.matches(Regex("/photo/[a-f0-9]{64}")))
        return File(root,key.substringAfterLast('/'))
    }
    fun savePhoto(bytes:ByteArray):String{
        val key="/photo/"+MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
        photo(key).writeBytes(bytes)
        return key
    }
    fun photos(v:JSONObject)=buildSet<String>{
        val meals=v.array("meals")
        for(i in 0 until meals.length()){
            val a=meals.getJSONObject(i).array("photos")
            for(j in 0 until a.length())add(a.getString(j))
        }
    }
    var conflict by mutableStateOf<JSONObject?>(null)
    fun sync(){
        if(origin.isEmpty()||busy)return
        val cookie=CookieManager.getInstance().getCookie(origin)?:run{status="Sign in to sync";return}
        busy=true
        status="Syncing…"
        scope.launch{
            suspend fun request(path:String,body:ByteArray?=null)=withContext(Dispatchers.IO){
                val c=URL(origin+path).openConnection() as HttpsURLConnection
                try{
                    c.instanceFollowRedirects=false
                    c.connectTimeout=15000
                    c.readTimeout=30000
                    c.setRequestProperty("Cookie",cookie)
                    if(body!=null){
                        c.requestMethod="PUT"
                        c.setRequestProperty("Origin",origin)
                        c.setRequestProperty("X-Pace","1")
                        c.doOutput=true
                        c.outputStream.use{it.write(body)}
                    }
                    check(c.responseCode==200)
                    c.inputStream.use{it.readBytes()}
                }finally{c.disconnect()}
            }
            try{
                val rows=JSONArray(String(request("/days")))
                val server=mutableMapOf<String,JSONObject>()
                for(i in 0 until rows.length()){
                    val row=rows.getJSONObject(i)
                    val d=row.getString("date")
                    server[d]=row
                    for(key in photos(row))if(!photo(key).exists()){
                        check(savePhoto(request(key))==key)
                    }
                    val local=day(d)
                    if(!local.optBoolean("dirty")&&row.optInt("rev")>local.optInt("rev"))write(row)
                }
                for(d in dates()){
                    val v=day(d)
                    if(!v.optBoolean("dirty"))continue
                    val remote=server[d]
                    if(v.optInt("rev")!=(remote?.optInt("rev")?:0)){
                        conflict=remote
                        status="Review changes for "+d
                        return@launch
                    }
                    val snapshot=v.toString()
                    v.remove("dirty")
                    for(key in photos(v))if(remote==null||key !in photos(remote))request(key,photo(key).readBytes())
                    val rev=String(request("/days",v.toString().toByteArray())).trim().toInt()
                    val current=day(d)
                    if(current.toString()==snapshot)current.remove("dirty")
                    write(current.put("rev",rev))
                }
                status="Synced"
                if(dates().any{day(it).optBoolean("dirty")})scope.launch{delay(500);sync()}
            }catch(e:Exception){status="Saved locally · retry sync or sign in"}
            finally{busy=false}
        }
    }
}
