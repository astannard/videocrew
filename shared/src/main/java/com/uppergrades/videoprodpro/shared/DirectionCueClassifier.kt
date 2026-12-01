package com.uppergrades.videoprodpro.shared

enum class DirectionCueKind {
    LOOK_LEFT,
    LOOK_RIGHT,
    LOOK_UP,
    LOOK_DOWN,
    LOOK_CAMERA,
    SMILE,
    GESTURE,
    NOD,
    LEAN_IN,
    STEP_BACK,
    HOLD_PAUSE,
    GENERIC,
}

data class DirectionCueIcon(
    val kind: DirectionCueKind,
    val isSmiling: Boolean = false,
)

object DirectionCueClassifier {

    private val lookLeftRegex = Regex(
        """\b(look(ing)?|glance|glancing|turn(ing)?|face|facing|head|eyes|gaze)\b.{0,22}\bleft\b|\bleft\s+off[\s-]?camera\b|\bto\s+the\s+left\b""",
    )
    private val lookRightRegex = Regex(
        """\b(look(ing)?|glance|glancing|turn(ing)?|face|facing|head|eyes|gaze)\b.{0,22}\bright\b|\bright\s+off[\s-]?camera\b|\bto\s+the\s+right\b""",
    )
    private val lookUpRegex = Regex(
        """\b(look(ing)?|glance|glancing|eyes|gaze|chin)\b.{0,16}\bup(ward)?\b""",
    )
    private val lookDownRegex = Regex(
        """\b(look(ing)?|glance|glancing|eyes|gaze|chin)\b.{0,16}\bdown(ward)?\b""",
    )
    private val smileRegex = Regex("""\b(smil(e|ing)|grin(ning)?|laugh(ing)?|warm\s+expression)\b""")
    private val gestureRegex = Regex(
        """\b(gestur(e|ing)|point(ing)?|wav(e|ing)|hand(s)?|hold\s+up|show\s+the)\b""",
    )
    private val nodRegex = Regex("""\bnod(ding|s)?\b""")
    private val leanInRegex = Regex("""\b(lean(ing)?\s+in|move\s+closer|step\s+closer|close[\s-]?up)\b""")
    private val stepBackRegex = Regex("""\b(step\s+back|lean(ing)?\s+back|pull\s+back|wide\s+shot)\b""")
    private val cameraRegex = Regex(
        """\b(into\s+the\s+lens|at\s+the\s+lens|into\s+(the\s+)?camera|at\s+(the\s+)?camera|eye\s+contact|framed?\s+center|center\s+frame)\b""",
    )
    private val holdPauseRegex = Regex("""\b(pause|hold|wait|beat|freeze|breathe?)\b""")

    fun classify(directionText: String): DirectionCueIcon {
        val text = directionText.lowercase()
        val smiling = smileRegex.containsMatchIn(text)

        val kind = when {
            lookLeftRegex.containsMatchIn(text) -> DirectionCueKind.LOOK_LEFT
            lookRightRegex.containsMatchIn(text) -> DirectionCueKind.LOOK_RIGHT
            lookUpRegex.containsMatchIn(text) -> DirectionCueKind.LOOK_UP
            lookDownRegex.containsMatchIn(text) -> DirectionCueKind.LOOK_DOWN
            gestureRegex.containsMatchIn(text) -> DirectionCueKind.GESTURE
            nodRegex.containsMatchIn(text) -> DirectionCueKind.NOD
            leanInRegex.containsMatchIn(text) -> DirectionCueKind.LEAN_IN
            stepBackRegex.containsMatchIn(text) -> DirectionCueKind.STEP_BACK
            cameraRegex.containsMatchIn(text) -> DirectionCueKind.LOOK_CAMERA
            smiling -> DirectionCueKind.SMILE
            holdPauseRegex.containsMatchIn(text) -> DirectionCueKind.HOLD_PAUSE
            else -> DirectionCueKind.GENERIC
        }
        return DirectionCueIcon(kind = kind, isSmiling = smiling)
    }
}
