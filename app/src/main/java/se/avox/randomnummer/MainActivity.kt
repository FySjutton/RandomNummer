package se.avox.randomnummer

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.max
import kotlin.math.pow

class MainActivity : AppCompatActivity() {
    private var autoRandomize: Boolean = false
    private var autoSpeed: Int = 1

    private val handler = Handler(Looper.getMainLooper())
    private var counts = AtomicIntegerArray(10)
    private var lastNumber = AtomicInteger(0)
    private lateinit var statRows: List<Triple<TextView, TextView, TextView>>
    private var randomizeJob: Job? = null

    private fun seekToSpeed(progress: Int): Int {
        val t = progress.toDouble() / 500
        return (1 + (1000000 - 1) * t.pow(6)).toInt().coerceAtLeast(1)
    }

    private val uiUpdateRunnable = object : Runnable {
        override fun run() {
            if (autoRandomize) {
                updateStats()
                handler.post(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        statRows = (1..10).map { i ->
            val row = findViewById<View>(resources.getIdentifier("stat_$i", "id", packageName))
            Triple(
                row.findViewById(R.id.stat_number),
                row.findViewById(R.id.stat_count),
                row.findViewById(R.id.stat_pct)
            )
        }

        findViewById<View>(android.R.id.content).setOnClickListener {
            val number = (1..10).random()
            counts.incrementAndGet(number - 1)
            lastNumber.set(number)
            updateStats()
        }

        val autoSpeedSeek = findViewById<SeekBar>(R.id.autoSpeed)
        val speedText = findViewById<TextView>(R.id.speedText)
        autoSpeedSeek.max = 500
        val autoRandomizeBtn = findViewById<Button>(R.id.auto_randomize)
        resetAll()

        autoRandomizeBtn.setOnClickListener {
            autoRandomize = !autoRandomize
            autoSpeedSeek.isVisible = autoRandomize
            speedText.isVisible = autoRandomize

            if (autoRandomize) {
                randomizeJob = CoroutineScope(Dispatchers.Default).launch {
                    val batchRate = 100
                    while (isActive) {
                        val batchSize = max(autoSpeed / batchRate, 1)
                        val delayMs = if (autoSpeed >= batchRate) {
                            1000L / batchRate
                        } else {
                            1000L / autoSpeed
                        }
                        repeat(batchSize) {
                            val number = (1..10).random()
                            counts.incrementAndGet(number - 1)
                            lastNumber.set(number)
                        }
                        delay(delayMs)
                    }
                }
                handler.post(uiUpdateRunnable)
            } else {
                randomizeJob?.cancel()
                handler.removeCallbacks(uiUpdateRunnable)
                updateStats()
            }

            autoRandomizeBtn.setActive(autoRandomize)
        }

        autoSpeedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                autoSpeed = seekToSpeed(progress)
                speedText.text = "%,d/sek".format(autoSpeed)
            }
            override fun onStartTrackingTouch(p0: SeekBar?) {}
            override fun onStopTrackingTouch(p0: SeekBar?) {}
        })

        findViewById<Button>(R.id.clear_all).setOnClickListener {
            resetAll()
        }
    }

    fun resetAll() {
        autoRandomize = false
        randomizeJob?.cancel()
        handler.removeCallbacks(uiUpdateRunnable)
        counts = AtomicIntegerArray(10)
        lastNumber.set(0)
        autoSpeed = 1
        findViewById<TextView>(R.id.total).text = "Totalt: 0"
        findViewById<TextView>(R.id.speedText).text = "%,d/sek".format(autoSpeed)

        findViewById<Button>(R.id.auto_randomize).setActive(false)

        val autoSpeedSeek = findViewById<SeekBar>(R.id.autoSpeed)
        autoSpeedSeek.isVisible = false
        autoSpeedSeek.progress = 0
        findViewById<TextView>(R.id.speedText).isVisible = false

        statRows.forEachIndexed { i, (numView, countView, pctView) ->
            numView.text = (i + 1).toString()
            countView.text = "0"
            pctView.text = "0,000%"
        }
    }

    fun updateStats() {
        val last = lastNumber.get()
        if (last > 0) {
            findViewById<TextView>(R.id.number).text = last.toString()
        }
        val total = (0 until 10).sumOf {
            counts.get(it)
        }
        findViewById<TextView>(R.id.total).text = "Totalt: " + total

        if (total == 0) {
            return
        }
        statRows.forEachIndexed { i, (_, countView, pctView) ->
            countView.text = counts.get(i).toString()
            pctView.text = "%.3f%%".format(counts.get(i) * 100.0 / total)
        }
    }

    fun Button.setActive(active: Boolean) {
        backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (active) "#3B6D11" else "#A32D2D"))
        setTextColor(Color.parseColor(if (active) "#EAF3DE" else "#FCEBEB"))
    }

    override fun onDestroy() {
        super.onDestroy()
        randomizeJob?.cancel()
        handler.removeCallbacks(uiUpdateRunnable)
    }
}