package app.pace.training

import java.util.Locale
fun clock(s:Int)=String.format(Locale.US,"%d:%02d",s/60,s%60)
fun pace(s:Int,m:Double)=if(m>=10) clock((s*1000/m+0.5).toInt()) else "—"
data class Phase(val name:String,val seconds:Int=0,val metres:Int=0){
    fun remaining(s:Int,m:Double)=when {
        seconds>0 -> seconds-s
        metres>0 -> kotlin.math.ceil(metres-m).toInt()
        else -> Int.MAX_VALUE
    }
}
fun cue(p:Int,target:Int)=when{
    target<=0 -> ""
    p>target+10 -> "Speed up slightly"
    p<target-10 -> "Ease off"
    else -> "On target"
}
