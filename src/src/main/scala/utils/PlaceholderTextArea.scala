package utils

import scala.swing.TextArea
import utils.Styles._
import java.awt.Color
import java.awt.event.FocusEvent
import java.awt.event.FocusListener


// TextArea class with placeholder (placeholders not being native in swing/TextArea)
class PlaceholderTextArea(rows: Int, cols: Int, placeholder: String) extends TextArea(rows, cols) {
  foreground = Color.GRAY
  text = placeholder

  listenTo(keys) // Used to listen to key events
  peer.addFocusListener(new FocusListener {
    override def focusGained(e: FocusEvent): Unit = {
      if (text == placeholder) {
        text = ""
        foreground = Color.BLACK
      }
    }

    override def focusLost(e: FocusEvent): Unit = {
      if (text.isEmpty) {
        text = placeholder
        foreground = Color.GRAY
      }
    }
  })
}