package app.pace.training

import android.Manifest
import android.content.Intent
import android.graphics.*
import android.os.*
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDate
import java.io.ByteArrayOutputStream
import org.json.*
import kotlinx.coroutines.*

val ink=Color(0xff104d40)
val lime=Color(0xffcefa9b)
@Composable fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(shape=MaterialTheme.shapes.extraLarge,color=Color.White,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
@Composable fun Heading(t:String)=Text(t,fontWeight=FontWeight.Bold,fontSize=20.sp)
@Composable fun Field(title:String,value:String,set:(String)->Unit)=OutlinedTextField(value,set,label={Text(title)},modifier=Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium)
class Main:ComponentActivity(){
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        Log.init(this)
        setContent{
            MaterialTheme(colorScheme=lightColorScheme(primary=ink,onSurface=ink,background=Color(0xfff2f5f0))){
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                    Box(Modifier.safeDrawingPadding()){Home()}
                }
            }
        }
    }
    override fun onResume(){super.onResume();if(Log.origin.isNotEmpty())Log.sync()}
    @Composable fun Home(){
        var d by rememberSaveable{mutableStateOf(today())}
        var tab by rememberSaveable{mutableIntStateOf(0)}
        var login by rememberSaveable{mutableStateOf(false)}
        val v=remember(d,Log.version){Log.day(d)}
        if(login){Connect{login=false};return}
        Log.conflict?.let{remote->
            val date=remote.getString("date")
            AlertDialog(onDismissRequest={Log.conflict=null},title={Text("Two versions · "+date)},
                text={Text("Choose which day's records to keep. The other version will be replaced. Tap outside to decide later.")},
                confirmButton={TextButton(onClick={Log.edit(date){it.put("rev",remote.getInt("rev"))};Log.conflict=null}){Text("Keep phone")}},
                dismissButton={TextButton(onClick={Log.write(remote);Log.conflict=null;Log.sync()}){Text("Keep cloud")}})
        }
        Column(Modifier.padding(horizontal=14.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Text("/// Pace",fontWeight=FontWeight.Black,fontSize=26.sp)
                TextButton(onClick={login=true}){Text(if(Log.origin.isEmpty())"Connect Pace" else "Account")}
                TextButton(onClick={Log.sync()},enabled=!Log.busy&&Log.origin.isNotEmpty()){Text("Sync")}
            }
            Text(Log.status,fontSize=13.sp)
            if(Run.active)Live()
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={d=LocalDate.parse(d).minusDays(1).toString()}){Text("‹",fontSize=25.sp)}
                Heading(d)
                TextButton(onClick={d=today()}){Text("Today")}
                TextButton(onClick={d=LocalDate.parse(d).plusDays(1).toString()}){Text("›",fontSize=25.sp)}
            }
            TabRow(tab){listOf("Workout","Meals","History").forEachIndexed{i,label->Tab(tab==i,{tab=i},text={Text(label)})}}
            key(tab,d){
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    when(tab){
                        0->Workout(d,v)
                        1->Meals(d,v)
                        else->{
                            if(Log.dates().isEmpty())Text("Completed runs, meals and results appear here.")
                            for(date in Log.dates()){
                                val x=Log.day(date)
                                Panel{
                                    Heading(date+if(x.optBoolean("done"))"  ✓" else "")
                                    Text(listOf("km" to " km","time" to "","weight" to " kg","push" to " push-ups","sit" to " sit-ups").mapNotNull{(k,u)->x.optString(k).takeIf{it.isNotBlank()}?.plus(u)}.joinToString(" · "))
                                    Row{
                                        TextButton(onClick={d=date;tab=0}){Text("Workout")}
                                        TextButton(onClick={d=date;tab=1}){Text("Meals ("+x.array("meals").length()+")")}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    @Composable fun Workout(d:String,v:JSONObject){
        val plan=Log.plans.optJSONObject(d)
        val steps=plan?.optJSONArray("plan")?:JSONArray()
        Surface(color=ink,shape=MaterialTheme.shapes.extraLarge,modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(22.dp)){
                Text(if(v.optBoolean("done"))"COMPLETE" else "IPPT   /   30 MIN",color=lime)
                Text(steps.optString(0,"Training log"),fontSize=29.sp,fontWeight=FontWeight.Bold,color=Color.White)
            }
        }
        Panel{
            Heading("Session plan")
            if(steps.length()==0)Text("Connect your private Pace site to load your programme.")
            for(i in 1 until steps.length()){
                val j=i-1
                Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(v.array("steps").optBoolean(j),{checked->Log.edit(d){it.array("steps").put(j,checked)}})
                    Text(steps.getString(i).replace("|","\n"))
                }
            }
            Text("Carbyne 415 Black · 4–41.5 kg in 1.5 kg steps",fontSize=13.sp)
        }
        if(!Run.active)Start(d,plan?.optJSONArray("seq")?:JSONArray())
        Panel{
            Heading("Results")
            for((k,title) in listOf("km" to "Distance (km)","time" to "Time (mm:ss)","push" to "Push-ups","sit" to "Sit-ups","weight" to "Weight (kg)","effort" to "Effort / 10","notes" to "Sets, load and notes")){
                Field(title,v.optString(k)){s->Log.edit(d){it.put(k,s)}}
            }
            val done=v.optBoolean("done")
            Button(onClick={Log.edit(d){it.put("done",!done)}}){Text(if(done)"Undo completion" else "Complete workout")}
        }
        val runs=v.array("runs")
        for(i in 0 until runs.length()){
            val r=runs.getJSONObject(i)
            Panel{
                Heading("Run · "+clock(r.getInt("s"))+" · "+r.getDouble("m").toInt()+" m")
                val a=r.array("list")
                for(j in 0 until a.length()){
                    val x=a.getJSONObject(j)
                    Text(x.getString("name")+" · "+clock(x.getInt("s"))+" · "+x.getDouble("m").toInt()+" m · "+pace(x.getInt("s"),x.getDouble("m"))+"/km")
                }
            }
        }
    }
    @Composable fun Start(d:String,seq:JSONArray){
        var target by rememberSaveable{mutableStateOf("")}
        var audio by rememberSaveable{mutableStateOf(true)}
        var mode by rememberSaveable{mutableIntStateOf(if(seq.length()>0)0 else 1)}
        val permissions=rememberLauncherForActivityResult(RequestMultiplePermissions()){grants->
            if(grants[Manifest.permission.ACCESS_FINE_LOCATION]==true){
                val phases=when(mode){0->seq.toString();2->"""[{"name":"2.4 km test","m":2400}]""";else->"[]"}
                startForegroundService(Intent(this,Run::class.java).setAction("Start").putExtra("date",d).putExtra("phases",phases).putExtra("speak",audio)
                    .putExtra("target",if(target.isBlank())0 else target.substringBefore(':').toInt()*60+target.substringAfter(':').toInt()))
            }else Log.status="Allow precise location for GPS"
        }
        Panel{
            Heading("GPS run")
            listOf("Scheduled intervals","Open run","2.4 km test").forEachIndexed{i,t->
                if(i!=0||seq.length()>0)Row(verticalAlignment=Alignment.CenterVertically){RadioButton(mode==i,{mode=i});Text(t)}
            }
            Field("Target pace (m:ss / km, optional)",target){target=it}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(audio,{audio=it});Text("Spoken cues and countdowns")}
            Button(onClick={
                val p=mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
                if(Build.VERSION.SDK_INT>=33)p.add(Manifest.permission.POST_NOTIFICATIONS)
                permissions.launch(p.toTypedArray())
            },enabled=target.isBlank()||target.matches(Regex("[0-9]{1,2}:[0-5][0-9]"))){Text("Start GPS run")}
            Text("Wait for a GPS fix before locking your screen.",fontSize=13.sp)
        }
    }
    @Composable fun Live(){
        Panel{
            Heading(if(Run.paused)"Paused" else "Live run")
            Text(Run.runSummary)
            Row{
                for(cmd in listOf(if(Run.paused)"Resume" else "Pause","Split","Finish")){
                    TextButton(onClick={startService(Intent(this@Main,Run::class.java).setAction(cmd))}){Text(cmd)}
                }
            }
        }
    }

    @Composable fun Meals(d:String,v:JSONObject){
        val meals=v.array("meals")
        var idx by rememberSaveable{mutableIntStateOf(-1)}
        var draft by rememberSaveable{mutableStateOf("{}")}
        val item=JSONObject(draft)
        val images=item.array("photos")
        var preparing by remember{mutableStateOf(false)}
        val scope=rememberCoroutineScope()
        fun attach(uri:android.net.Uri?){
            if(uri!=null){
                preparing=true
                scope.launch{
                    try{
                        val key=withContext(Dispatchers.IO){
                            val bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->
                                val size=info.size
                                val scale=maxOf(size.width,size.height)/1200.0
                                if(scale>1)decoder.setTargetSize(maxOf(1,(size.width/scale).toInt()),maxOf(1,(size.height/scale).toInt()))
                                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                            }
                            val bytes=ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.JPEG,82,bytes)
                            Log.savePhoto(bytes.toByteArray())
                        }
                        images.put(key);draft=item.toString()
                    }catch(e:Exception){Log.status="Unable to add photo"}
                    finally{preparing=false}
                }
            }
        }
        val gallery=rememberLauncherForActivityResult(GetContent()){attach(it)}
        val capture=remember{
            val folder=java.io.File(cacheDir,"meal").apply{mkdirs()}
            androidx.core.content.FileProvider.getUriForFile(this,packageName+".photos",java.io.File(folder,"capture.jpg"))
        }
        val camera=rememberLauncherForActivityResult(TakePicture()){ok->if(ok)attach(capture)}
        fun total(k:String)=(0 until meals.length()).sumOf{meals.getJSONObject(it).optDouble(k,0.0)}.toInt()
        Panel{
            Heading("Daily nutrition")
            Text("${total("kcal")} kcal  /  2,000–2,200   ·   ${total("protein")} g  /  130–150 g")
        }
        Panel{
            Heading(if(idx<0)"Add a meal" else "Edit meal")
            if(!preparing){
                for((k,t) in listOf("kind" to "Meal type","food" to "What did you eat?","kcal" to "Calories","protein" to "Protein (g)")){
                    Field(t,item.optString(k)){draft=item.put(k,it).toString()}
                }
                for(i in 0 until images.length()){
                    Photo(images.getString(i))
                    TextButton(onClick={images.remove(i);draft=item.toString()}){Text("Remove photo")}
                }
                Row{
                    TextButton(onClick={try{camera.launch(capture)}catch(e:android.content.ActivityNotFoundException){Log.status="Camera unavailable"}}){Text("Take photo")}
                    TextButton(onClick={gallery.launch("image/*")}){Text("Gallery")}
                }
                Row{
                    Button(onClick={
                        if(item.optString("kind").isBlank())item.put("kind","Snack")
                        Log.edit(d){val a=it.array("meals");a.put(if(idx<0)a.length() else idx,item)}
                        idx=-1;draft="{}"
                    },enabled=images.length()>0||item.optString("food").isNotBlank()){Text("Save meal")}
                    TextButton(onClick={idx=-1;draft="{}"}){Text("Clear")}
                }
            }else Text("Preparing photo…")
        }
        for(i in 0 until meals.length()){
            val m=meals.getJSONObject(i)
            Panel{
                Heading(m.optString("kind"))
                Text(m.optString("food"))
                val pics=m.array("photos")
                for(j in 0 until pics.length())Photo(pics.getString(j))
                Text(m.optString("kcal")+" kcal · "+m.optString("protein")+" g protein")
                Row{
                    TextButton(enabled=!preparing,onClick={idx=i;draft=m.toString()}){Text("Edit")}
                    TextButton(enabled=!preparing,onClick={
                        android.app.AlertDialog.Builder(this@Main).setMessage("Delete this meal?").setPositiveButton("Delete"){_,_->
                            Log.edit(d){it.array("meals").remove(i)};idx=-1;draft="{}"
                        }.setNegativeButton("Cancel",null).show()
                    }){Text("Delete")}
                }
            }
        }
    }
    @Composable fun Photo(key:String){
        val img=remember(key){BitmapFactory.decodeFile(Log.photo(key).path)?.asImageBitmap()}
        if(img!=null)Image(img,"Meal photo",Modifier.fillMaxWidth().heightIn(max=220.dp))
    }
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    @Composable fun Connect(close:()->Unit){
        var siteUrl by remember{mutableStateOf(Log.origin)}
        var open by remember{mutableStateOf(false)}
        BackHandler{close()}
        Column(Modifier.fillMaxSize().padding(12.dp)){
            TextButton(onClick=close){Text("‹ Back")}
            if(!open){
                Heading("Connect your private Pace site")
                Text("Paste your own Pace URL. Signing in links this device and syncs local logs and photos to that site.")
                if(Log.origin.isEmpty())Field("https://…chatgpt.site",siteUrl){siteUrl=it.trim().trimEnd('/')} else Text(siteUrl)
                Button(enabled=siteUrl.matches(Regex("https://[a-z0-9-]+[.][a-z0-9-]+[.]chatgpt[.]site")),onClick={open=true}){Text("Continue to sign in")}
            }else AndroidView(factory={ctx->
                WebView(ctx).apply{
                    settings.javaScriptEnabled=true
                    settings.domStorageEnabled=true
                    settings.allowFileAccess=false
                    settings.allowContentAccess=false
                    webViewClient=object:WebViewClient(){
                        override fun onPageFinished(view:WebView,page:String){
                            if(page.trimEnd('/')!=siteUrl)return
                            view.evaluateJavascript("""(()=>{
                              if(typeof schedule!=='function'||typeof plan!=='function')return null;
                              const rows={};
                              for(let n=-90;n<=90;n++){
                                const d=plus(today(),n);
                                rows[d]={plan:plan(d),seq:schedule(d)}
                              }
                              return rows
                            })()"""){raw->
                                if(raw!=null&&raw.startsWith("{")&&view.url?.trimEnd('/')==siteUrl){
                                    CookieManager.getInstance().flush()
                                    Log.connect(siteUrl,JSONObject(raw))
                                    view.stopLoading()
                                    close()
                                }
                            }
                        }
                    }
                    loadUrl(siteUrl)
                }
            },modifier=Modifier.fillMaxSize())
        }
    }
}
