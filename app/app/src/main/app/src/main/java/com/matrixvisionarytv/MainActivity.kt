package com.matrixvisionarytv

import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.*
import java.net.URL
import java.net.HttpURLConnection

data class Channel(
    val name: String,
    val url: String
)

class MainActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView
    private lateinit var adapter: ArrayAdapter<String>

    private val channels = mutableListOf<Channel>()
    private val scope =
        CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(15, 15, 15))
        }

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(Color.rgb(30, 30, 30))
        }

        left.layoutParams = LinearLayout.LayoutParams(
            0, -1, 0.35f
        )

        val title = TextView(this).apply {
            text = "MatrixVisionaryTV"
            textSize = 22f
            setTextColor(Color.GREEN)
        }

        val add = Button(this).apply {
            text = "+ Lista M3U"
            setOnClickListener { showM3UDialog() }
        }

        status = TextView(this).apply {
            text = "Bienvenido a MatrixVisionaryTV"
            setTextColor(Color.WHITE)
            setPadding(0, 15, 0, 15)
        }

        val list = ListView(this)

        adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            mutableListOf()
        )

        list.adapter = adapter

        list.setOnItemClickListener { _, _, position, _ ->
            playChannel(channels[position])
        }

        left.addView(title)
        left.addView(add)
        left.addView(status)

        left.addView(
            list,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        playerView = PlayerView(this).apply {
            useController = true
            setBackgroundColor(Color.BLACK)
        }

        playerView.layoutParams =
            LinearLayout.LayoutParams(0, -1, 0.65f)

        root.addView(left)
        root.addView(playerView)

        setContentView(root)

        player = ExoPlayer.Builder(this).build()
        playerView.player = player
    }

    private fun showM3UDialog() {

        val input = EditText(this).apply {
            hint = "Introduce URL M3U"
        }

        AlertDialogBuilder(input)
    }

    private fun AlertDialogBuilder(input: EditText) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Agregar lista M3U")
            .setView(input)
            .setPositiveButton("Cargar") { _, _ ->
                val url = input.text.toString().trim()

                if (url.startsWith("https://") ||
                    url.startsWith("http://")) {
                    loadM3U(url)
                } else {
                    status.text = "URL no válida"
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun loadM3U(url: String) {

        status.text = "Cargando canales..."

        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {

                    val connection =
                        URL(url).openConnection() as HttpURLConnection

                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000

                    try {
                        if (connection.responseCode !in 200..299) {
                            throw Exception("Error HTTP")
                        }

                        val loaded = mutableListOf<Channel>()
                        var name = "Canal"

                        connection.inputStream.bufferedReader().useLines {
                            lines ->
                            lines.forEach { line ->
                                val value = line.trim()

                                if (value.startsWith("#EXTINF:")) {
                                    name = value.substringAfterLast(",")
                                        .trim()
                                } else if (
                                    value.startsWith("http://") ||
                                    value.startsWith("https://")
                                ) {
                                    loaded.add(Channel(name, value))
                                }
                            }
                        }

                        loaded
                    } finally {
                        connection.disconnect()
                    }
                }

                channels.clear()
                channels.addAll(result)

                adapter.clear()
                adapter.addAll(channels.map { it.name })
                adapter.notifyDataSetChanged()

                status.text =
                    "${channels.size} canales cargados"

            } catch (e: Exception) {
                status.text = "Error: ${e.message}"
            }
        }
    }

    private fun playChannel(channel: Channel) {
        status.text = "Reproduciendo: ${channel.name}"

        player?.apply {
            setMediaItem(MediaItem.fromUri(channel.url))
            prepare()
            play()
        }
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        scope.cancel()
        super.onDestroy()
    }
}
