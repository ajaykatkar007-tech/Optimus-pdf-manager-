package com.example

import android.app.Application
import com.example.data.local.FolioDatabase
import com.example.data.local.UserPreferences
import com.example.data.pdf.PdfEngine
import com.example.data.repository.FolioRepository

class FolioApp : Application() {
    lateinit var repository: FolioRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = FolioDatabase.getInstance(this)
        val prefs = UserPreferences(this)
        val pdfEngine = PdfEngine(this)
        repository = FolioRepository(this, db, prefs, pdfEngine)
    }
}
