package com.alarmatika.app.system.scheduler

object AlarmIntents {
    const val ACTION_ALARM_TRIGGER = "com.alarmatika.app.action.ALARM_TRIGGER"
    const val ACTION_ALARM_SNOOZE_TRIGGER = "com.alarmatika.app.action.ALARM_SNOOZE_TRIGGER"
    const val ACTION_ALARM_RETRIGGER = "com.alarmatika.app.action.ALARM_RETRIGGER"

    const val ACTION_SERVICE_START = "com.alarmatika.app.action.SERVICE_START"
    const val ACTION_SERVICE_DISMISS = "com.alarmatika.app.action.SERVICE_DISMISS"
    const val ACTION_SERVICE_SNOOZE = "com.alarmatika.app.action.SERVICE_SNOOZE"
    const val ACTION_SERVICE_UPDATE_PROGRESS = "com.alarmatika.app.action.SERVICE_UPDATE_PROGRESS"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_SNOOZE_COUNT_USED = "extra_snooze_count_used"
    const val EXTRA_SOLVED_COUNT = "extra_solved_count"
    const val EXTRA_WRONG_ATTEMPTS = "extra_wrong_attempts"
    const val EXTRA_TRIGGER_TYPE = "extra_trigger_type"

    const val TRIGGER_TYPE_SCHEDULED = "SCHEDULED"
    const val TRIGGER_TYPE_SNOOZE = "SNOOZE"
    const val TRIGGER_TYPE_RETRIGGER = "RETRIGGER"
}
