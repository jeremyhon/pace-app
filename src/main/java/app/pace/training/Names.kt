package app.pace.training

private val exerciseNames=mapOf(
    "Plank" to "Forearm plank",
    "Bodyweight squats" to "Bodyweight squat",
    "Rows" to "Bench-supported single-arm dumbbell row",
    "One-arm row" to "Bench-supported single-arm dumbbell row",
    "Bench press" to "Flat dumbbell bench press",
    "Goblet squat" to "Dumbbell goblet squat",
    "Romanian deadlift" to "Dumbbell Romanian deadlift",
    "Shoulder press" to "Standing dumbbell overhead press",
    "Reverse lunges" to "Bodyweight reverse lunge",
    "Calf raises" to "Standing dumbbell calf raise",
    "Curls" to "Standing dumbbell biceps curl",
    "Pull-ups or negatives" to "Overhand pull-up or slow negative pull-up"
)
fun fullName(name:String)=exerciseNames[name]?:name
fun oldName(name:String)=exerciseNames.entries.firstOrNull{it.value==name}?.key?:name
