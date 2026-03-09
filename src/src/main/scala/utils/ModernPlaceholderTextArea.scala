package utils

import scala.swing.TextArea
import scala.swing.Graphics2D
import java.awt.{Color, Font}
import java.awt.event.FocusEvent
import java.awt.event.FocusListener

class ModernPlaceholderTextArea(rows: Int, cols: Int, placeholder: String) extends TextArea(rows, cols) {
  foreground = Color.BLACK
  font = new Font("Segoe UI", Font.PLAIN, 14) // font moderne
  peer.setOpaque(true)
  peer.setBackground(Color.WHITE)

  private var showingPlaceholder = true

  listenTo(keys)
  peer.addFocusListener(new FocusListener {
    override def focusGained(e: FocusEvent): Unit = {
      if (showingPlaceholder) {
        text = ""
        showingPlaceholder = false
        repaint()
      }
    }

    override def focusLost(e: FocusEvent): Unit = {
      if (text.isEmpty) {
        showingPlaceholder = true
        repaint()
      }
    }
  })

  override def paintComponent(g: Graphics2D): Unit = {
    super.paintComponent(g)
    if (showingPlaceholder && text.isEmpty) {
      val g2: Graphics2D = g
      g2.setColor(new Color(150, 150, 150, 180)) // gris clair semi-transparent
      g2.setFont(font.deriveFont(Font.ITALIC))
      val padding = 5
      g2.drawString(placeholder, padding, font.getSize + padding)
    }
  }
}
