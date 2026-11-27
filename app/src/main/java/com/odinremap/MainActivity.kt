package com.odinremap

import android.app.Activity
import android.os.Bundle
import android.service.quicksettings.TileService
import android.content.ComponentName
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** Edit the saved profiles, or apply one directly. Opened from the launcher or by long-pressing the tile. */
class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private val rows = mutableListOf<Row>()

    private class Row(val view: View, val name: EditText, val m1: Spinner, val m2: Spinner)

    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(24), px(24), px(24), px(24))
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
        })
        status = TextView(this).apply {
            textSize = 15f
            setPadding(0, px(8), 0, px(16))
        }
        root.addView(status)
        root.addView(TextView(this).apply {
            text = "Profiles (the tile cycles through these in order)"
            textSize = 13f
            alpha = 0.7f
        })

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(16), 0, 0)
            addView(button("Add profile") { addRow(Profile("New", ButtonSettings.NONE, ButtonSettings.NONE)) })
            addView(button("Save") { save() })
            addView(button("Reset to defaults") {
                ButtonSettings.resetProfiles(this@MainActivity)
                load()
                toast("Defaults restored")
                refreshTile()
            })
        })

        actionBar?.hide()
        setContentView(ScrollView(this).apply {
            addView(root)
            // Android 15 draws apps edge-to-edge: keep content clear of the status/nav bars.
            setOnApplyWindowInsetsListener { v, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(i.left, i.top, i.right, i.bottom)
                insets
            }
        })
        load()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun load() {
        list.removeAllViews()
        rows.clear()
        ButtonSettings.loadProfiles(this).forEach { addRow(it) }
    }

    private fun addRow(p: Profile) {
        val labels = ButtonSettings.KEYS.map { it.label }
        fun spinner(code: Int) = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(ButtonSettings.KEYS.indexOfFirst { it.code == code }.coerceAtLeast(0))
        }
        val name = EditText(this).apply {
            setText(p.name)
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
            minEms = 6
        }
        val m1 = spinner(p.m1)
        val m2 = spinner(p.m2)
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, px(8), 0, px(8))
            addView(name)
            addView(label("M1"))
            addView(m1)
            addView(label("M2"))
            addView(m2)
        }
        val row = Row(view, name, m1, m2)
        view.addView(button("Apply") { applyNow(profileOf(row)) })
        view.addView(button("✕") {
            if (rows.size > 1) { rows.remove(row); list.removeView(view) } else toast("Keep at least one profile")
        })
        rows += row
        list.addView(view)
    }

    private fun profileOf(r: Row) = Profile(
        r.name.text.toString(),
        ButtonSettings.KEYS[r.m1.selectedItemPosition].code,
        ButtonSettings.KEYS[r.m2.selectedItemPosition].code,
    )

    private fun save() {
        ButtonSettings.saveProfiles(this, rows.map { profileOf(it) })
        toast("Saved")
        refreshTile()
    }

    private fun applyNow(p: Profile) {
        worker.execute {
            val msg = try {
                ButtonSettings.apply(p); "Applied: M1=${ButtonSettings.label(p.m1)}, M2=${ButtonSettings.label(p.m2)}"
            } catch (e: Exception) {
                "Failed: ${e.message}"
            }
            runOnUiThread { toast(msg); refreshStatus(); refreshTile() }
        }
    }

    private fun refreshStatus() {
        worker.execute {
            val text = try {
                val (m1, m2) = ButtonSettings.read()
                "Now: M1 = ${m1?.let(ButtonSettings::label) ?: "?"}, M2 = ${m2?.let(ButtonSettings::label) ?: "?"}"
            } catch (e: Exception) {
                "Can't reach PServerBinder: ${e.message}"
            }
            runOnUiThread { status.text = text }
        }
    }

    private fun refreshTile() =
        TileService.requestListeningState(this, ComponentName(this, RemapTileService::class.java))

    private fun label(t: String) = TextView(this).apply {
        text = t
        setPadding(px(12), 0, px(4), 0)
    }

    private fun button(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
