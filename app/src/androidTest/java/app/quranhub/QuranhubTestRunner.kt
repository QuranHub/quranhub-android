package app.quranhub

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

class QuranhubTestRunner : AndroidJUnitRunner() {

    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, TestQuranhubApplication::class.java.name, context)
}
