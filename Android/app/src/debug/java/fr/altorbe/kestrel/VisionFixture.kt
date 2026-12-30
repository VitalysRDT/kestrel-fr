package fr.altorbe.kestrel

import android.app.Activity
import android.graphics.*
import android.os.Bundle
import android.view.View

// Debug only. The answer exists only as pixels, never in the accessibility tree.
class VisionFixture : Activity() {
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        if (intent.getBooleanExtra("controls",false)) {
            val panel = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setBackgroundColor(Color.WHITE)
            }
            val result = android.widget.TextView(this).apply { textSize=36f; setTextColor(Color.BLACK) }
            val colors = listOf(Color.rgb(12,82,187),Color.rgb(241,114,10),Color.rgb(0,125,69))
            for (color in colors.shuffled()) {
                val value = (100..999).random()
                panel.addView(android.widget.Button(this).apply {
                    text = "Option " + (100..999).random()
                    textSize = 24f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(color)
                    setOnClickListener { result.text = value.toString() }
                }, resources.displayMetrics.widthPixels*3/4, (100*resources.displayMetrics.density).toInt())
            }
            panel.addView(result)
            setContentView(panel)
            return
        }
        val second = intent.getBooleanExtra("second",false)
        setContentView(object:View(this) {
            override fun onDraw(canvas: Canvas) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                val x = width/2f
                val y = height/2f
                val r = width*.32f
                canvas.drawColor(Color.WHITE)
                p.color = if (second) Color.rgb(10,135,80) else Color.rgb(108,43,196)
                if (second) canvas.drawRect(x-r,y-r,x+r,y+r,p) else canvas.drawCircle(x,y,r,p)
                p.textSize = r*.65f
                p.textAlign = Paint.Align.CENTER
                p.color = Color.WHITE
                canvas.drawText(if (second) "862" else "417",x,y-(p.descent()+p.ascent())/2,p)
            }
        })
    }
}
