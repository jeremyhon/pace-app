package app.pace.training

data class Station(
    val name:String,val description:String,val step:Int,
    val set:Int=1,val sets:Int=1,val reps:Int=0,val load:Double?=null,
    val seconds:Int=0,val round:Int=0,val half:Boolean=false
){
    val label get()=when{
        round>0->"Round $round of 2"
        sets>1->"Set $set of $sets"
        else->"Single stage"
    }
    val side get()=description.contains("side")||fullName(name).contains("single-arm")
    val cue get()=when(oldName(name)){
        "Push-ups"->"Keep your body straight. Lower under control and fully extend your arms."
        "Sit-ups"->"Keep your feet planted. Return your shoulders to the mat each rep."
        "Rows","One-arm row"->"Pull toward your hip. Complete both sides before logging one set."
        "Bench press"->"Keep both feet planted and lower the dumbbells slowly."
        "Goblet squat","Bodyweight squats"->"Brace your trunk. Keep your whole foot grounded."
        "Romanian deadlift"->"Hinge at your hips and keep the weights close to your legs."
        "Shoulder press"->"Keep your ribs down as you press overhead."
        "Plank"->"Keep shoulders over elbows and hips level."
        "Reverse lunges"->"Step back with control. Count reps per side."
        "Curls"->"Keep your elbows still and avoid swinging."
        "Calf raises"->"Pause at the top, then lower slowly."
        else->""
    }
}
fun routine(rows:List<String>):List<Station>{
    val circuit=rows.firstOrNull()?.startsWith("Two rounds|")==true
    val all=rows.flatMapIndexed { idx, row ->
        val n=fullName(row.substringBefore('|'))
        val desc=row.substringAfter('|',"")
        val weight=Regex("([0-9.]+) kg").find(desc)?.groupValues?.get(1)?.toDouble()
        val mult=Regex("""^(\d+) × (\d+)(?![\d.]| kg)""").find(desc)
        val timed=Regex("""^(\d+) (sec|min)""").find(desc)
        val half=desc.contains("half reps")
        val count=if(half)3 else mult?.groupValues?.get(1)?.toInt()?:1
        val goal=mult?.groupValues?.get(2)?.toInt()?:desc.takeWhile{it.isDigit()}.toIntOrNull()?:0
        val duration=(timed?.groupValues?.get(1)?.toInt()?:0)*if(timed?.groupValues?.get(2)=="min")60 else 1
        if(n=="Two rounds")emptyList() else (1..count).map { i ->
            val reps=when{
                half&&i>1->1
                duration>0&&n in listOf("Push-ups","Sit-ups")->1
                duration>0||n=="2.4 km run"->0
                else->goal
            }
            Station(n,desc,idx,i,count,reps,weight,if(i>1)0 else duration,half=half&&i>1)
        }
    }
    if(!circuit)return all
    val (walk,body)=all.partition{it.name=="Walk"}
    return (1..2).flatMap{round->body.map{it.copy(round=round)}}+walk
}
fun remaining(until:Long,now:Long)=((until-now+999)/1000).coerceAtLeast(0).toInt()
fun weightAt(index:Int)=4.0+1.5*index.coerceIn(0,25)

