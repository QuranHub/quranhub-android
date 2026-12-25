package app.quranhub.core.data.model

/** How many ayas of [sura] have downloaded audio of that reciter. */
data class SuraAudioCount(val reciterId: String, val sura: Int, val ayas: Int)
