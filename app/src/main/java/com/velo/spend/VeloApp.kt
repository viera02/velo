package com.velo.spend

import android.app.Application
import com.velo.spend.data.db.VeloDatabase
import com.velo.spend.data.prefs.VeloPrefs
import com.velo.spend.data.repo.VeloRepository

class VeloApp : Application() {
    val database: VeloDatabase by lazy { VeloDatabase.get(this) }
    val prefs: VeloPrefs by lazy { VeloPrefs(this) }
    val repository: VeloRepository by lazy { VeloRepository(this, database.dao(), prefs) }
}
