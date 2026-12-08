package android.app

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View

open class Activity : Context() {
    open fun onCreate(savedInstanceState: Bundle?) {}
    open fun onDestroy() {}
    open fun finish() {}
    open fun setContentView(view: View) {}
    open fun setContentView(layoutResID: Int) {}
}

open class Application : Context() {
    /** Present so extensions that register lifecycle callbacks link on desktop. */
    interface ActivityLifecycleCallbacks {
        fun onActivityCreated(activity: Activity?, savedInstanceState: Bundle?)
        fun onActivityStarted(activity: Activity?)
        fun onActivityResumed(activity: Activity?)
        fun onActivityPaused(activity: Activity?)
        fun onActivityStopped(activity: Activity?)
        fun onActivitySaveInstanceState(activity: Activity?, outState: Bundle?)
        fun onActivityDestroyed(activity: Activity?)
    }

    open fun registerActivityLifecycleCallbacks(callbacks: ActivityLifecycleCallbacks?) {}
    open fun unregisterActivityLifecycleCallbacks(callbacks: ActivityLifecycleCallbacks?) {}
}

open class Dialog(val context: Context) : DialogInterface {
    open fun show() {}
    open fun dismiss() {}
    open fun cancel() {}
    override fun cancelDialog() {}
    override fun dismissDialog() {}
}
