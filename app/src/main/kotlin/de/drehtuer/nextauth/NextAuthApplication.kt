package de.drehtuer.nextauth

import android.app.Application

class NextAuthApplication : Application() {
    val objects by lazy { AppObjects(this) }
}
