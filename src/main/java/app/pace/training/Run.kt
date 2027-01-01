package app.pace.training

import android.app.*
import android.content.*
import android.location.*
import android.os.*
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import org.json.*
import java.util.Locale

class Run: Service(), LocationListener {
    companion object {
        var active by mutableStateOf(false)
        var paused by mutableStateOf(false)
        var runSummary by mutableStateOf("")
    }
    val handler=Handler(Looper.getMainLooper())
    val phases=mutableListOf<Phase>()
    val splits=JSONArray()
    var date=today()
    var previous:Location?=null
    var start=0L
    var pauseAt=0L
    var seconds=0
    var metres=0.0
    var ss=0
    var sm=0.0
    var target=0
    var ready=false
    var voice:TextToSpeech?=null
    var wake:PowerManager.WakeLock?=null
    var spoken=-1
    var coachAt=30
    var lastFix=0L
    val recent=ArrayDeque<Pair<Int,Double>>()
    val gps get()=getSystemService(LocationManager::class.java)!!
    val notifications get()=getSystemService(NotificationManager::class.java)!!
    fun now()=SystemClock.elapsedRealtime()
    override fun onBind(intent:Intent)=null
    fun say(msg:String){if(ready)voice?.speak(msg,TextToSpeech.QUEUE_FLUSH,null,"coach")}
    fun notification():Notification {
        val open=PendingIntent.getActivity(this,1,Intent(this,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
        val b=Notification.Builder(this,"runs").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(if(paused)"Pace · Paused" else "Pace · "+phases.firstOrNull()?.name)
            .setContentText(runSummary).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setStyle(Notification.BigTextStyle().bigText(runSummary))
        for(cmd in listOf(if(paused)"Resume" else "Pause","Finish")){
            val action=PendingIntent.getService(this,2,Intent(this,Run::class.java).setAction(cmd),PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,cmd,action).build())
        }
        return b.build()
    }
    @android.annotation.SuppressLint("MissingPermission")
    override fun onStartCommand(intent:Intent?,flags:Int,id:Int):Int{
        when(intent?.action){
            "Start" -> if(!active){
                Log.init(this)
                date=intent.getStringExtra("date")?:today()
                target=intent.getIntExtra("target",0)
                val a=JSONArray(intent.getStringExtra("phases")?:"[]")
                for(i in 0 until a.length()){
                    val p=a.getJSONObject(i)
                    phases.add(Phase(p.getString("name"),p.optInt("sec"),p.optInt("m")))
                }
                if(phases.isEmpty())phases.add(Phase("Open run"))
                active=true
                paused=false
                runSummary="Waiting for GPS"
                notifications.createNotificationChannel(NotificationChannel("runs","Active runs",NotificationManager.IMPORTANCE_LOW))
                startForeground(41,notification())
                wake=getSystemService(PowerManager::class.java)!!.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Pace:Run").apply{acquire(4*3600000L)}
                if(intent.getBooleanExtra("speak",true))voice=TextToSpeech(this){code->
                    ready=code==TextToSpeech.SUCCESS
                    voice?.language=Locale.US
                    say(if(start==0L)"Waiting for GPS" else phases.firstOrNull()?.name.orEmpty())
                }
                try{gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,this)}
                catch(e:Exception){Log.status="GPS unavailable";stopSelf();return START_NOT_STICKY}
                handler.post(timer)
            }
            "Finish" -> if(active)finish() else stopSelf()
            "Pause" -> if(active&&!paused){pauseAt=now();paused=true;previous=null;say("Paused")}
            "Resume" -> if(active&&paused){
                if(start>0)start+=now()-pauseAt
                paused=false
                recent.clear()
                say("Resume")
            }
            "Split" -> if(active&&!paused&&start>0)advance()
            else -> if(!active)stopSelf()
        }
        return START_NOT_STICKY
    }
    override fun onLocationChanged(loc:Location){
        if(!active||paused||loc.accuracy>25||now()-loc.elapsedRealtimeNanos/1000000>10000)return
        lastFix=now()
        if(start==0L){start=now();say("Start. "+phases.first().name)}
        previous?.let{
            val dt=(loc.elapsedRealtimeNanos-it.elapsedRealtimeNanos)/1e9
            val d=loc.distanceTo(it)
            if(dt<=0)return
            if(dt<20){
                if(d<maxOf(3f,loc.accuracy*.45f)||d/dt>9||(loc.hasSpeed()&&loc.speed==0f))return
                metres+=d
            }
        }
        previous=loc
    }
    override fun onProviderDisabled(provider:String){previous=null}
    override fun onProviderEnabled(provider:String){}
    @Deprecated("Legacy GPS")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    fun record(){
        if(seconds>ss)splits.put(JSONObject().put("name",phases.first().name).put("m",metres-sm).put("s",seconds-ss))
        ss=seconds;sm=metres;recent.clear();coachAt=seconds+30;spoken=-1
    }
    fun advance(){
        record()
        if(phases.first().seconds+phases.first().metres>0)phases.removeAt(0)
        if(phases.isEmpty())finish() else say(phases.first().name)
    }
    fun finish(){
        active=false
        if(phases.isNotEmpty())record()
        if(seconds>0){
            Log.edit(date){
                it.array("runs").put(JSONObject().put("s",seconds).put("m",metres).put("list",splits))
                it.put("done",true)
                it.put("time",clock(seconds)).put("km",String.format(Locale.US,"%.2f",metres/1000))
            }
        }
        stopSelf()
    }
    val timer=object:Runnable{
        override fun run(){
            if(!active)return
            if(!paused&&start>0){
                seconds=((now()-start)/1000).toInt()
                val f=phases.first()
                val left=f.remaining(seconds-ss,metres-sm)
                recent.add(seconds to metres)
                while(recent.size>21)recent.removeFirst()
                val (s,m)=recent.first()
                val current=pace(seconds-s,metres-m)
                if(left<=0)advance()
                else if(f.seconds>0&&left in listOf(10,3,2,1)&&spoken!=left){
                    say(if(left==10)"Ten seconds" else left.toString());spoken=left
                }else if(f.metres>0&&left<=50&&spoken<0){say("Fifty metres left");spoken=50}
                else if(seconds>=coachAt&&left>12&&metres-m>15&&!Regex("walk|warm|cool",RegexOption.IGNORE_CASE).containsMatchIn(f.name)){
                    val p=((seconds-s)*1000/(metres-m)).toInt()
                    say("Pace "+p/60+" minutes "+p%60+" seconds per kilometre. "+cue(p,target))
                    coachAt=seconds+30
                }
                if(!active)return
                val remaining=when{f.seconds>0->clock(left.coerceAtLeast(0));f.metres>0->"$left m";else->""}
                runSummary=f.name+" "+remaining+" · "+clock(seconds)+"\n"+metres.toInt()+" m · "+current+"/km · avg "+pace(seconds,metres)+"/km"+if(now()-lastFix>15000)" · GPS lost" else ""
            }
            notifications.notify(41,notification())
            handler.postDelayed(this,1000)
        }
    }
    override fun onDestroy(){
        active=false;paused=false;handler.removeCallbacks(timer)
        gps.removeUpdates(this)
        voice?.shutdown()
        wake?.let{if(it.isHeld)it.release()}
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}

