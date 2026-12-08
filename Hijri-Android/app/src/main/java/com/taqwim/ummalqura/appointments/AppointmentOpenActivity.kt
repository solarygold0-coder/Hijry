package com.taqwim.ummalqura.appointments

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.taqwim.ummalqura.MainActivity
import com.taqwim.ummalqura.security.MissedOpenRequest

/** Private activity destination for immutable notification PendingIntents, never a public command gateway. */
class AppointmentOpenActivity: Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request=runCatching {MissedOpenRequest.parse(intent.getStringExtra("missed_id"),
            intent.getLongExtra("missed_revision",-1),intent.getLongExtra("missed_event",0))}.getOrNull()
        if(request!=null)AppointmentScheduler.receiveAsync(this,Intent().setAction(AppointmentScheduler.DISMISS)
            .putExtra("id",request.id).putExtra("revision",request.revision).putExtra("event",request.event)) { }
        startActivity(Intent(this,MainActivity::class.java).putExtra("open_appointments",true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
