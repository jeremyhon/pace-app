package app.pace.training

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

private data class Diagram(val image:Int,val start:String,val end:String,val cue:String)
private val guides=mapOf(
    "Bench-supported single-arm dumbbell row" to Diagram(R.drawable.form_row, "Arm extended", "Pull to hip", "Rest one hand and the same-side knee on the bench. Keep your back flat. Pull the other elbow toward your hip without rotating, then lower slowly. Repeat on both sides."),
    "Flat dumbbell bench press" to Diagram(R.drawable.form_bench, "Lower to chest", "Press up", "Lie on a flat bench with feet planted. Hold one dumbbell in each hand. Lower beside your chest with wrists over elbows, then press up together."),
    "Dumbbell goblet squat" to Diagram(R.drawable.form_goblet, "Hold at chest", "Sit down", "Hold one dumbbell upright at your chest. Bend your knees and hips together, keeping your heels down. Push through both feet to stand."),
    "Dumbbell Romanian deadlift" to Diagram(R.drawable.form_hinge, "Stand tall", "Hinge at hips", "Hold a dumbbell in each hand. Soften your knees and push your hips back. Keep the weights close to your legs. Stop before your back rounds and stand tall."),
    "Standing dumbbell overhead press" to Diagram(R.drawable.form_press, "Shoulder height", "Press overhead", "Stand tall with one dumbbell at each shoulder. Keep your ribs down. Press overhead, then lower under control."),
    "Bodyweight reverse lunge" to Diagram(R.drawable.form_lunge, "Stand tall", "Step back", "Step one foot back and bend both knees. Keep your front foot planted and push through it to return. Count reps on each side."),
    "Standing dumbbell calf raise" to Diagram(R.drawable.form_calf, "Heels down", "Rise onto toes", "Hold a dumbbell at each side. Rise onto the balls of both feet, pause, then slowly lower your heels."),
    "Standing dumbbell biceps curl" to Diagram(R.drawable.form_curl, "Arms down", "Curl up", "Hold a dumbbell in each hand, palms forward. Keep elbows beside your ribs and curl without swinging. Lower slowly."),
    "Overhand pull-up or slow negative pull-up" to Diagram(R.drawable.form_pull, "Chin over bar", "Lower slowly", "Grip the bar with palms facing away. Pull your chin above the bar and lower slowly. For negatives, use a stable step to start at the top and practise only the descent.")
)
@Composable fun FormGuide(name:String,show:Boolean=false){
    val title=fullName(name)
    val guide=guides[title]?:return
    var visible by rememberSaveable(title){mutableStateOf(show)}
    Column(Modifier.fillMaxWidth()){
        TextButton(onClick={visible=!visible}){
            Text(if(visible)"Hide form guide  −" else "Show form guide  +")
        }
        if(visible){
            Image(painterResource(guide.image),title+" · "+guide.start+" to "+guide.end,Modifier.fillMaxWidth().heightIn(max=180.dp))
            Row(Modifier.fillMaxWidth()){
                for(t in listOf(guide.start,guide.end)) Text(t,Modifier.weight(1f),fontSize=13.sp,textAlign=TextAlign.Center,color=ink)
            }
            Text(guide.cue,Modifier.padding(vertical=10.dp),fontSize=15.sp)
        }
    }
}
