/***********************************************************************

 Copyright (c) 2019 Jean-Marie Jacquet and the CoordiNam Lab members
 (University of Namur, Belgium)

 Permission is hereby granted, free of charge, to any person obtaining
 a  copy of  this  software and  associated  documentation files  (the
 "Software"), to  deal in the Software  without restriction, including
 without limitation the  rights to use, copy,  modify, merge, publish,
 distribute, sublicense,  and/or sell copies  of the Software,  and to
 permit persons to whom the Software is furnished to do so, subject to
 the following conditions:
 
 The  above  copyright notice  and  this  permission notice  shall  be
 included in all copies or substantial portions of the Software.
 
 THE  SOFTWARE IS  PROVIDED "AS  IS",  WITHOUT WARRANTY  OF ANY  KIND,
 EXPRESS OR  IMPLIED, INCLUDING BUT  NOT LIMITED TO THE  WARRANTIES OF
 MERCHANTABILITY,    FITNESS   FOR    A    PARTICULAR   PURPOSE    AND
 NONINFRINGEMENT. IN NO  EVENT SHALL THE AUTHORS  OR COPYRIGHT HOLDERS
 BE LIABLE  FOR ANY CLAIM, DAMAGES  OR OTHER LIABILITY, WHETHER  IN AN
 ACTION OF  CONTRACT, TORT OR  OTHERWISE, ARISING  FROM, OUT OF  OR IN
 CONNECTION WITH  THE SOFTWARE  OR THE  USE OR  OTHER DEALINGS  IN THE
 SOFTWARE.
 
************************************************************************/


package ab_window_agents

import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import tools.BachToMCRL2
import utils.PlaceholderTextArea

import scala.swing._
import scala.swing.event._


class BachToMcrl2Window(bb: ABBlackboard, scenes: ABSetOfScenes) extends Frame {
  
    title = "Bach → mCRL2"
    visible = true
    minimumSize = new java.awt.Dimension(800, 600)

    val inputArea = new PlaceholderTextArea(10, 80, "Enter the code to translate")
    val outputArea = new TextArea(10, 80) { editable = false }
    val translateButton = new Button { text = "Translate" }
    contents = new BorderPanel {
        layout(new ScrollPane(inputArea)) = BorderPanel.Position.North
        layout(new FlowPanel { contents += translateButton }) = BorderPanel.Position.Center
        layout(new ScrollPane(outputArea)) = BorderPanel.Position.South
    }

    listenTo(translateButton)
    reactions += {
        case ButtonClicked(`translateButton`) =>
        try {
            val parser = new AnimBachSimulParser()
            val prgm = parser.parse_prgm(inputArea.text)
            outputArea.text = BachToMCRL2.translatePrgm(prgm)
        } catch {
            case e: Exception => outputArea.text = s"Parsing/translation error: ${e.getMessage}"
        }
    }
}