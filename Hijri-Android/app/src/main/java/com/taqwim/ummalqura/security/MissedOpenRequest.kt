package com.taqwim.ummalqura.security

/** Preserve legacy reminder IDs while rejecting malformed or oversized private launch data. */
data class MissedOpenRequest(val id: String,val revision: Long,val event: Long) {
    companion object {
        fun parse(id: String?,revision: Long,event: Long): MissedOpenRequest? =
            if(id.isNullOrBlank() || id.length>128 || id.any {it.isISOControl()} || revision<0 || event<=0)null
            else MissedOpenRequest(id,revision,event)
    }
}
