package app.pace.training

import android.Manifest
import android.content.Intent
import android.graphics.*
import android.os.*
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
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
        enableEdgeToEdge(
            statusBarStyle=androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT),
            navigationBarStyle=androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT,android.graphics.Color.TRANSPARENT)
        )
        Log.init(this)
        setContent{
            MaterialTheme(colorScheme=lightColorScheme(primary=ink,onSurface=ink,surface=Color.White,secondaryContainer=Color(0xffe1eee7),onSecondaryContainer=ink,background=Color(0xfff2f5f0))){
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
        var coaching by rememberSaveable{mutableStateOf(false)}
        val plan=Log.plans.optJSONObject(d)
        val steps=plan?.optJSONArray("plan")?:JSONArray()
        val stages=routine((1 until steps.length()).map{steps.getString(it)}).takeWhile{it.name!="2.4 km run"}
        if(coaching){Coach(d,v,stages){coaching=false};return}
        Column(Modifier.padding(horizontal=14.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Text("/// Pace",fontWeight=FontWeight.Black,fontSize=25.sp)
                var menu by remember{mutableStateOf(false)}
                Box{
                    TextButton(onClick={if(Log.origin.isEmpty())login=true else menu=true}){
                        Text(if(Log.origin.isEmpty())"Connect Pace" else when(Log.status){
                            "Synced"->"✓  Synced  ▾"
                            "Syncing…"->"Syncing…"
                            "Saved on device"->"On device  ▾"
                            else->"Check sync  ▾"
                        })
                    }
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                        DropdownMenuItem(text={Text(Log.status)},onClick={},enabled=false)
                        DropdownMenuItem(text={Text("Sync now")},onClick={menu=false;Log.sync()},enabled=!Log.busy)
                        DropdownMenuItem(text={Text("Account & programme")},onClick={menu=false;login=true})
                    }
                }
            }
            TabRow(tab,containerColor=Color.Transparent,contentColor=ink){
                listOf("Workout","Meals","History").forEachIndexed{i,label->Tab(tab==i,{tab=i},text={Text(label,fontWeight=if(tab==i)FontWeight.Bold else FontWeight.Normal)})}
            }
            if(Run.active)Live()
            if(tab!=2){
                val date=LocalDate.parse(d)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={d=date.minusDays(1).toString()}){Text("‹",fontSize=27.sp)}
                    TextButton(onClick={
                        android.app.DatePickerDialog(this@Main,{_,y,m,day->d=LocalDate.of(y,m+1,day).toString()},date.year,date.monthValue-1,date.dayOfMonth).show()
                    }){Text((if(d==today())"Today · " else "")+date.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM")),fontSize=16.sp,fontWeight=FontWeight.Bold)}
                    if(d!=today())TextButton(onClick={d=today()}){Text("Today")}
                    TextButton(onClick={d=date.plusDays(1).toString()}){Text("›",fontSize=27.sp)}
                }
            }
            key(tab,d){
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    when(tab){
                        0->Workout(d,v,stages){coaching=true}
                        1->Meals(d,v)
                        else->{
                            val days=Log.dates()
                            val km=days.sumOf{Log.day(it).optDouble("km",0.0)}
                            Banner("ALL TIME","Training history",days.count{Log.day(it).optBoolean("done")}.toString()+" sessions  ·  "+String.format(java.util.Locale.US,"%.2f km",km))
                            if(days.isEmpty())Text("Completed runs, meals and results appear here.")
                            for(date in Log.dates()){
                                val x=Log.day(date)
                                Panel{
                                    Text(date,fontSize=13.sp)
                                    Heading((Log.plans.optJSONObject(date)?.optJSONArray("plan")?.optString(0)?:"Training")+if(x.optBoolean("done"))"  ✓" else "")
                                    if(x.setLog().length()>0)Text(x.setLog().length().toString()+" stages logged")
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
    @Composable fun Workout(d:String,v:JSONObject,stages:List<Station>,startCoach:()->Unit){
        val plan=Log.plans.optJSONObject(d)
        val steps=plan?.optJSONArray("plan")?:JSONArray()
        val seq=plan?.optJSONArray("seq")?:JSONArray()
        val runs=v.array("runs")
        val completed=v.optBoolean("done")
        val count=v.setLog().length()
        val guided=stages.isNotEmpty()&&(seq.length()==0||steps.optString(0).startsWith("IPPT"))
        val summary=when{
            runs.length()>0->v.optString("km")+" km   ·   "+v.optString("time")+"   ·   "+pace(runs.getJSONObject(runs.length()-1).optInt("s"),runs.getJSONObject(runs.length()-1).optDouble("m",0.0))+"/km"
            guided->"$count / "+stages.size+" stages   ·   "+v.optInt("restLength",60)+" sec rest"
            seq.length()>0->steps.optString(2).replace("|","  ·  ")
            else->"Connect your site to load the training plan."
        }
        Banner(when{completed->"IPPT   /   COMPLETE";count>0->"IPPT   /   IN PROGRESS";else->"IPPT   /   30 MIN"},steps.optString(0,"Training log"),summary)
        if(guided&&count<stages.size&&!Run.active){
            Primary(if(count==0)"Start workout" else "Resume  ·  "+stages[count].name,action=startCoach)
        }
        if(!Run.active&&seq.length()>0&&(!completed||(guided&&runs.length()==0)))Start(d,seq)
        for(i in 0 until runs.length()){
            val r=runs.getJSONObject(i)
            Panel{
                Heading("Run "+(i+1)+"  ·  "+clock(r.getInt("s"))+"  ·  "+r.getDouble("m").toInt()+" m")
                Text("Average "+pace(r.getInt("s"),r.getDouble("m"))+"/km"+if(v.optString("effort").isNotBlank())"   ·   Effort "+v.optString("effort")+"/10" else "")
                if(r.has("ascent"))Text("Ascent  ·  "+r.getInt("ascent")+" m")
                if(v.optString("notes").isNotBlank())Text(v.optString("notes"))
                val a=r.array("list")
                for(j in 0 until a.length()){
                    val x=a.getJSONObject(j)
                    Text(x.getString("name")+" · "+clock(x.getInt("s"))+" · "+x.getDouble("m").toInt()+" m · "+pace(x.getInt("s"),x.getDouble("m"))+"/km")
                }
            }
        }
        SetHistory(d,v,stages,startCoach)
        if(steps.length()>1)Panel{
            var expanded by rememberSaveable{mutableStateOf(!completed)}
            TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Session plan  −" else "View original plan  +")}
            if(expanded)for(i in 1 until steps.length()){
                val parts=steps.getString(i).split('|')
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(v.array("steps").optBoolean(i-1))"✓" else i.toString().padStart(2,'0'),Modifier.width(38.dp),fontWeight=FontWeight.Bold,color=ink)
                    Column{
                        Text(fullName(parts.first()),fontWeight=FontWeight.SemiBold)
                        Text(parts.getOrNull(1).orEmpty(),fontSize=14.sp,color=Color(0xff526b63))
                        FormGuide(parts.first())
                    }
                }
                if(i<steps.length()-1)HorizontalDivider(color=Color(0xffe6ede9))
            }
        }
        if(!Run.active&&(seq.length()==0||(completed&&(!guided||runs.length()>0)))){
            var extra by rememberSaveable{mutableStateOf(false)}
            OutlinedButton(onClick={extra=!extra},modifier=Modifier.fillMaxWidth()){Text(if(extra)"Hide GPS options" else if(runs.length()>0)"Record another run" else "Start a separate GPS run")}
            if(extra)Start(d,seq)
        }
        Panel{
            var expanded by rememberSaveable{mutableStateOf(false)}
            TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide results  −" else "Weight, effort & manual results  +")}
            if(expanded){
            Heading("Results")
            for((k,title) in listOf("km" to "Distance (km)","time" to "Time (mm:ss)","push" to "Push-ups","sit" to "Sit-ups","weight" to "Weight (kg)","effort" to "Effort / 10","notes" to "Sets, load and notes")){
                Field(title,v.optString(k)){s->Log.edit(d){it.put(k,s)}}
            }
            val done=v.optBoolean("done")
            Button(onClick={Log.edit(d){it.put("done",!done)}}){Text(if(done)"Undo completion" else "Complete workout")}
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
            var options by rememberSaveable{mutableStateOf(false)}
            TextButton(onClick={options=!options}){Text((listOf("Scheduled intervals","Open run","2.4 km test")[mode])+if(audio)"  ·  Voice on  ▾" else "  ·  Voice off  ▾")}
            if(options){
            listOf("Scheduled intervals","Open run","2.4 km test").forEachIndexed{i,t->
                if(i!=0||seq.length()>0)Row(verticalAlignment=Alignment.CenterVertically){RadioButton(mode==i,{mode=i});Text(t)}
            }
            Field("Target pace (m:ss / km, optional)",target){target=it}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(audio,{audio=it});Text("Spoken cues and countdowns")}
            }
            Button(modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),onClick={
                val p=mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
                if(Build.VERSION.SDK_INT>=33)p.add(Manifest.permission.POST_NOTIFICATIONS)
                permissions.launch(p.toTypedArray())
            },enabled=target.isBlank()||target.matches(Regex("[0-9]{1,2}:[0-5][0-9]"))){Text(if(seq.optJSONObject(0)?.optInt("m")==2400&&mode==0)"Start 2.4 km test" else "Start GPS run")}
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

