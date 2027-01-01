package app.pace.training
 
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import org.json.*

fun JSONObject.setLog()=array("strengthSets")
fun JSONObject.logged(i:Int)=setLog().optJSONObject(i)
fun JSONObject.refreshProgress(stages:List<Station>){
    val checked=JSONArray()
    for((step,indexes) in stages.indices.groupBy{stages[it].step}){
        checked.put(step,indexes.all{logged(it)?.optBoolean("skipped")==false})
    }
    if(stages.any{it.round>0})checked.put(0,stages.indices.filter{stages[it].round>0}.all{logged(it)?.optBoolean("skipped")==false})
    put("steps",checked)
}
fun JSONObject.line():String{
    if(optBoolean("skipped"))return "Skipped"
    val bits=mutableListOf<String>()
    if(has("reps"))bits.add(optString("reps")+if(optBoolean("side"))" / side" else " reps")
    if(has("kg"))bits.add(optString("kg")+" kg"+if(optBoolean("total"))" total" else " each")
    if(has("seconds"))bits.add(clock(optInt("seconds")))
    return bits.joinToString(" · ").ifEmpty{"Done"}
}
@Composable fun Counter(title:String,value:String,minus:()->Unit,plus:()->Unit){
    Column{
        Text(title,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            FilledTonalButton(onClick=minus){Text("−",fontSize=24.sp)}
            Text(value,fontSize=26.sp,fontWeight=FontWeight.Bold)
            FilledTonalButton(onClick=plus){Text("+",fontSize=22.sp)}
        }
    }
}
@Composable fun Primary(label:String,enabled:Boolean=true,action:()->Unit){
    Button(onClick=action,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp),shape=MaterialTheme.shapes.large){
        Text(label,fontSize=16.sp,fontWeight=FontWeight.Bold)
    }
}
@Composable fun Banner(tag:String,title:String,summary:String){
    Surface(color=ink,shape=MaterialTheme.shapes.extraLarge,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(tag,color=lime,fontWeight=FontWeight.Bold,fontSize=12.sp,letterSpacing=1.sp)
            Text(title,fontSize=30.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold,color=Color.White)
            if(summary.isNotEmpty())Text(summary,color=Color(0xffd7ede3),fontSize=15.sp)
        }
    }
}
@Composable fun SetHistory(d:String,v:JSONObject,stages:List<Station>,reopen:()->Unit){
    val log=v.setLog()
    if(log.length()==0)return
    Panel{
        Heading("Workout log")
        val recorded=(0 until log.length()).map{log.getJSONObject(it)}.filterNot{it.optBoolean("skipped")}
        val sets=recorded.count{it.has("reps")}
        val total=recorded.sumOf{it.optInt("reps")*if(it.optBoolean("side"))2 else 1}
        if(sets>0)Text("$sets sets  ·  $total reps",fontWeight=FontWeight.Bold)
        for(i in 0 until log.length()){
            val entry=log.getJSONObject(i)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(fullName(entry.optString("name")),Modifier.weight(1f),fontSize=14.sp)
                Text(entry.line(),fontWeight=FontWeight.SemiBold,fontSize=14.sp)
            }
        }
        if(stages.size>=log.length())TextButton(onClick={
            Log.edit(d){
                it.setLog().remove(log.length()-1)
                it.remove("restUntil");it.remove("stageUntil")
                it.put("done",false);it.refreshProgress(stages)
            }
            reopen()
        }){Text("Undo last entry")}
    }
}
@Composable fun Coach(d:String,v:JSONObject,stages:List<Station>,close:()->Unit){
    BackHandler{close()}
    val log=v.setLog()
    val i=log.length()
    val stage=stages.getOrNull(i)
    if(stage==null){LaunchedEffect(Unit){close()};return}
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    val restUntil=v.optLong("restUntil")
    val stageUntil=v.optLong("stageUntil")
    val rest=remaining(restUntil,now)
    val work=remaining(stageUntil,now)
    val end=maxOf(restUntil,stageUntil)
    LaunchedEffect(end){
        now=System.currentTimeMillis()
        if(end<=now)return@LaunchedEffect
        while(now<end){delay(250);now=System.currentTimeMillis()}
        runCatching{
            val tone=ToneGenerator(AudioManager.STREAM_MUSIC,75)
            try{tone.startTone(ToneGenerator.TONE_PROP_ACK,350);delay(400)}finally{tone.release()}
        }
    }
    val view=androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view){
        val old=view.keepScreenOn
        view.keepScreenOn=true
        onDispose{view.keepScreenOn=old}
    }
    key(i,rest>0){
        val prev=(i-1 downTo 0).mapNotNull{v.logged(it)}.firstOrNull{fullName(it.optString("name"))==stage.name&&!it.optBoolean("skipped")}
        val previousSession=remember(d,stage.name){
            Log.dates().asSequence().filter{it<d}.mapNotNull{date->
                val entries=Log.day(date).setLog()
                (entries.length()-1 downTo 0).mapNotNull{entries.optJSONObject(it)}.firstOrNull{
                    fullName(it.optString("name"))==stage.name&&!it.optBoolean("skipped")
                }?.let{date to it}
            }.firstOrNull()
        }
        val target=if(stage.half)maxOf(1,(v.logged(i-stage.set+1)?.optInt("reps")?:0)/2) else stage.reps
        var reps by rememberSaveable{mutableIntStateOf(if(stage.seconds>0)0 else target)}
        var idx by rememberSaveable{mutableIntStateOf((((prev?.optDouble("kg",stage.load?:4.0)?:stage.load?:4.0)-4)/1.5).toInt().coerceIn(0,25))}
        var seconds by rememberSaveable{mutableIntStateOf(stage.seconds)}
        val last=i==stages.lastIndex
        fun record(skip:Boolean){
            val entry=JSONObject().put("name",stage.name).put("set",stage.set).put("round",stage.round).put("skipped",skip)
            if(!skip){
                if(stage.reps>0)entry.put("reps",reps).put("side",stage.side)
                if(stage.load!=null)entry.put("kg",weightAt(idx)).put("total",stage.description.contains("total"))
                if(stage.seconds>0)entry.put("seconds",seconds)
            }
            Log.edit(d){x->
                if(x.setLog().length()!=i)return@edit
                x.setLog().put(entry)
                x.remove("stageUntil");x.remove("restUntil")
                x.refreshProgress(stages)
                if(last){
                    val count=(0..i).count{x.logged(it)?.optBoolean("skipped")==false}
                    x.put("done",count>0&&(!Log.plans.optJSONObject(d)?.optJSONArray("plan")?.optString(0).orEmpty().startsWith("IPPT")||x.array("runs").length()>0))
                }else if(!skip&&stage.name!="Warm up"&&stages[i+1].name!="Walk"){
                    x.put("restUntil",System.currentTimeMillis()+x.optInt("restLength",60)*1000L)
                }
            }
            if(last)close()
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                Text("WORKOUT   /   "+(i+1)+" of "+stages.size,fontWeight=FontWeight.Bold)
                TextButton(onClick=close){Text("Save & exit")}
            }
            LinearProgressIndicator(progress={i.toFloat()/stages.size},modifier=Modifier.fillMaxWidth(),color=ink)
            if(rest>0){
                Banner("REST",clock(rest),"Next  ·  "+stage.name+"  ·  "+stage.label)
                Panel{
                    Text(stage.description)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                        for(s in listOf(-15,15))OutlinedButton(onClick={Log.edit(d){it.put("restUntil",restUntil+s*1000L)}}){Text(if(s<0)"−15 sec" else "+15 sec")}
                    }
                    Primary("Skip rest"){Log.edit(d){it.remove("restUntil")}}
                }
                SetHistory(d,v,stages){}
            }else{
                Banner(stage.label.uppercase(),stage.name,if(stage.half)"Half your test result · $target reps" else stage.description)
                Panel{
                    FormGuide(stage.name,stage.set==1&&stage.round<2)
                    if(stage.cue.isNotBlank()&&stage.load==null&&stage.name!="Bodyweight reverse lunge")Text(stage.cue,fontSize=15.sp)
                    if(prev!=null)Text("Last set  ·  "+prev.line(),fontSize=14.sp,fontWeight=FontWeight.Bold)
                    else if(previousSession!=null)Text("Last time  ·  "+previousSession.first+"  ·  "+previousSession.second.line(),fontSize=14.sp)
                    if(stage.seconds>0){
                        if(work>0){
                            Text(clock(work),fontSize=42.sp,fontWeight=FontWeight.Bold)
                            OutlinedButton(onClick={
                                seconds=maxOf(1,stage.seconds-work)
                                Log.edit(d){it.remove("stageUntil")}
                            }){Text("Stop timer")}
                        }else{
                            Counter("Duration",clock(seconds),{seconds=maxOf(1,seconds-5)},{seconds+=5})
                            OutlinedButton(onClick={
                                seconds=stage.seconds
                                Log.edit(d){it.put("stageUntil",System.currentTimeMillis()+stage.seconds*1000L)}
                            }){Text(if(stageUntil>0)"Restart timer" else "Start "+clock(stage.seconds)+" timer")}
                        }
                    }
                    if(stage.reps>0){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            FilledTonalButton(onClick={reps=maxOf(0,reps-1)}){Text("−",fontSize=22.sp)}
                            OutlinedTextField(if(reps>0)reps.toString() else "",{raw->
                                if(raw.length<=3&&raw.all{it.isDigit()})reps=raw.toIntOrNull()?:0
                            },Modifier.weight(1f),singleLine=true,label={Text(if(stage.side)"Reps / side" else "Reps")},
                            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                            FilledTonalButton(onClick={reps=minOf(999,reps+1)}){Text("+",fontSize=22.sp)}
                        }
                    }
                    if(stage.load!=null){
                        val priorKg=previousSession?.second?.optDouble("kg",0.0)?:0.0
                        if(prev==null&&priorKg in 4.0..41.5&&priorKg!=weightAt(idx))TextButton(onClick={idx=((priorKg-4)/1.5).toInt()}){Text("Use last load · $priorKg kg")}
                        Counter(if(stage.description.contains("total"))"Total load" else "Per dumbbell",weightAt(idx).toString()+" kg",{idx=maxOf(0,idx-1)},{idx=minOf(25,idx+1)})
                        Text("Carbyne 415 Black  ·  1.5 kg increments",fontSize=12.sp)
                    }
                    Primary(if(last)"Log & finish" else if(stage.reps>0)"Log set" else "Complete stage",work==0&&(stage.reps==0||reps>0)){record(false)}
                    TextButton(onClick={record(true)}){Text("Skip this stage")}
                }
                if(!last){
                    Text("Up next  ·  "+stages[i+1].name+"  ·  "+stages[i+1].label,fontWeight=FontWeight.SemiBold)
                    Panel{
                        val r=v.optInt("restLength",60)
                        Counter("Rest between sets",clock(r),{Log.edit(d){it.put("restLength",maxOf(0,r-15))}},{Log.edit(d){it.put("restLength",minOf(300,r+15))}})
                    }
                }
                SetHistory(d,v,stages){}
            }
        }
    }
}

