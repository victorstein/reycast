package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenTasksTest {
    // Trimmed from a Tab S8 Ultra in DeX (One UI 8): Termux on screen, Calendar minimized.
    private val dump = """
        ACTIVITY MANAGER ACTIVITIES (dumpsys activity activities)
        Display #0 (activities from top to bottom):
          * Task{c96dbab #7 type=undefined dw=activatable U=0 visible=true visibleRequested=true mode=freeform translucent=true sz=1}
            * Task{d2d606b #398 type=standard A=10337:com.termux U=0 rootTaskId=7 visible=true mode=freeform sz=1}
              * Hist  #0: ActivityRecord{238283194 u0 com.termux/.app.TermuxActivity t398}
          * Task{c5a3d4d #8 type=undefined dw=minimized U=0 visible=false visibleRequested=false mode=freeform translucent=true sz=1}
            * Task{7fd9328 #421 type=standard A=10227:com.samsung.android.calendar U=0 rootTaskId=8 visible=false sz=1}
              * Hist  #1: ActivityRecord{25193804 u0 com.samsung.android.calendar/.EventActivity t421}
              * Hist  #0: ActivityRecord{25193803 u0 com.samsung.android.calendar/com.samsung.android.app.calendar.activity.MainActivity t421}
    """.trimIndent()

    @Test
    fun listsEachPackageWithATaskTopToBottom() {
        assertEquals(listOf("com.termux", "com.samsung.android.calendar"), OpenTasks.parse(dump))
    }

    @Test
    fun permissionDenialHasNoTasks() {
        assertEquals(emptyList<String>(), OpenTasks.parse("Permission Denial: can't dump ActivityManager"))
    }
}
