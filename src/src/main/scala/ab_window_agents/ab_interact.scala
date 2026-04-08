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
import ab_simulators._

import scala.swing._
import scala.swing.event._

import scala.swing.GridBagPanel._
import scala.swing.BorderPanel.Position._
import scala.swing.TabbedPane._

import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.plaf.nimbus.NimbusLookAndFeel

import java.awt.Insets
import java.awt.Color
import java.awt.Graphics2D
import utils.Styles

import scala.collection.mutable.Map
import scala.collection.mutable.ArrayBuffer


object InteractiveBlackboard extends SimpleSwingApplication {

   UIManager.setLookAndFeel(new NimbusLookAndFeel)

   var mybb = new ABBlackboard
   var mySetScenes = new ABSetOfScenes
   var mySimulParser = new AnimBachSimulParser

   var myListFilters = List[AB_VAR_SI_ELM]()
   var filtersOn = false

   def clear_store {

      mybb.clear_store
      store_to_label(mybb.storeContents) 
      println("Cleared the store")

   }


   def redisplay_store {

      store_to_label(mybb.storeContents)
      mySetScenes.redraw

   }


   def selected_bb_contents = {

     if (filtersOn) {
        mybb.selectedStoreContents(myListFilters)
     } else {
        mybb.storeContents
     }

   }

   def updateWarningMessage(message: String): Unit = {
      
      if (message.equals("No warning")) {
         theCurrentStore.warningMessage.text = message
         theCurrentStore.warningMessage.foreground = Color.GRAY
         theCurrentStore.warningMessage.font = Styles.secondaryFont
      } else {
         theCurrentStore.warningMessage.text = message
         theCurrentStore.warningMessage.foreground = Color.RED
         theCurrentStore.warningMessage.font = Styles.warningFont
      }
   }

   def tell_on_store {
      System.out.println("tell_on_store")
      val token_arg = theCurrentStore.theStoreButtons.theSTokenField.text
      try {
         val sit = mySimulParser.parse_stinfo(token_arg)
         try {
            System.out.println("si-term to add: " + sit)
            val multiplicity_arg = (theCurrentStore.theStoreButtons.theSDensityField.text).toInt
            for (i <- 1 to multiplicity_arg) { mybb.tell(sit) }
            store_to_label(selected_bb_contents)  
            mybb.print_store 
            updateWarningMessage("No warning")   
         } catch {
            case e: Exception => {
               updateWarningMessage(s"/!\\ Please enter integer /!\\ ${e.getMessage}")
               println("exception caught: " + e)
            }
         }
      } catch {
         case e: Exception => {
            updateWarningMessage(s"/!\\ Please enter a correct si-term /!\\ ${e.getMessage}")
            println("exception caught: " + e)
         }
      }

   }

   
   def get_from_store {

      val token_arg = theCurrentStore.theStoreButtons.theSTokenField.text
      try {      
         val sit = mySimulParser.parse_stinfo(token_arg)      
         try {
	         val multiplicity_arg = (theCurrentStore.theStoreButtons.theSDensityField.text).toInt
            for (i <- 1 to multiplicity_arg) { mybb.get(sit) }
            store_to_label(selected_bb_contents) 
            updateWarningMessage("No warning") 
	   } catch {
         case e: Exception => {
            updateWarningMessage(s"/!\\ Please enter integer /!\\ " + e)
            println("exception caught: " + e)
	     }
      }
      } catch {
         case e: Exception => {
            updateWarningMessage(s"/!\\ Please enter a correct si-term /!\\ " + e)
            println("exception caught: " + e)
         }
      }

   }

   def filter_the_store {

      val theFiltersField = theCurrentStore.theFilterButtons.theFilterSearchField.text
      try {      
         val lf = mySimulParser.parse_var_stinfo(theFiltersField)      
         myListFilters = lf
	      filtersOn = true
         store_to_label(selected_bb_contents)
         updateWarningMessage("No warning") 
      } catch {
         case e: Exception => {
            updateWarningMessage(s"/!\\ Error in list of filters /!\\ " + e)
            println("exception caught: " + e)
         }
      }

   }


   def unfilter_the_store {

      filtersOn = false
      store_to_label(selected_bb_contents)
      updateWarningMessage("No warning")  

   }
   

   //  Function to display the contents of the store in the window
   def store_to_label(theStore:Map[AB_SI_ELM,Int]) {

      System.out.println("store contents: " + theStore)

      // Correspond to the si-term in the store
      def newToken(sti:AB_SI_ELM,nb:Int) = { 
         new Label {  
            text = sti.ab_toString + " [" + nb.toString + "]" + "  "
            foreground = new java.awt.Color(0, 0, 0) 
         } 
      }

      theCurrentStore.bbObj.contents.clear() 

        if (theStore.isEmpty) {
            // Add the message "currently empty" if the store is empty
            theCurrentStore.bbObj.contents += new Label("currently empty") {
               font = Styles.secondaryFont
               foreground = Color.GRAY
            }
         } else {
            // Add the si-terms
            for ((t, d) <- theStore) {
               theCurrentStore.bbObj.contents += newToken(t, d)
            }
         }

      theCurrentStore.bbObj.revalidate()
      theCurrentStore.bbObj.repaint()	 

   }


   var nb_agent = 0

   def c_n_auto_agent {

      nb_agent = nb_agent + 1
      val new_auto_agent = new InteractiveAutoAgent(nb_agent,mybb,mySetScenes)
   }


   def c_n_inter_agent {

      nb_agent = nb_agent + 1
      val new_inter_agent = new InteractiveInterAgent(nb_agent,mybb,mySetScenes)
   }


   def c_n_proc_agent {

      nb_agent = nb_agent + 1
      val new_inter_agent = new InteractiveProcedureAgent(nb_agent,mybb,mySetScenes)
   }

   def c_n_model_checker_agent {

      nb_agent = nb_agent + 1
      val new_inter_agent = new InteractiveModelCheckerAgent(nb_agent,mybb,mySetScenes)
   }

   def c_n_rule_agent {

      nb_agent = nb_agent + 1
      val new_inter_agent = new InteractiveRuleAgent(mybb,mySetScenes)
   }

   def c_n_bach_to_mcrl2 {
      nb_agent = nb_agent + 1
      val new_inter_agent = new BachToMcrl2Window(mybb, mySetScenes)
   }

   def c_n_proof_translation {
      nb_agent = nb_agent + 1
      val new_window = new ProofTranslationWindow()
   }


/* ---------------------------------------------------------------------------------

   Window to introduce the store

   Buttons are : 

      theStoreClearButton, to clear the store
      theTellButton, to add a specified token with a specified density
      theGetButton, density to be treated
      theFilterButton, set list of declared var-si-terms to filter the
                       displayed contents of the store
      theUnfilterButton, set to unfilter
      
---------------------------------------------------------------------------------- */


   val theCurrentStore = new GridBagPanel {

      minimumSize = new java.awt.Dimension(850, 460)
      preferredSize = new java.awt.Dimension(850, 460)
      opaque = false

      // Used to set intructions to the girdBagPanel (current store). For instance how to place the children.
      val c = new Constraints


      // Store title
      val theStoreTitle = new Label {
         text = "Current Store"
         font = Styles.titleFont
         foreground = Color.BLACK
      }
       c.weightx = 0.5
       c.gridx = 0
       c.gridy = 0
       c.gridwidth = 2
       c.fill = Fill.None
       c.anchor = Anchor.West
       c.insets = new Insets(5,5,5,5)
       layout(theStoreTitle) = c

       // Store clear button
       val theStoreClearButton = new Button { text = "Clear" }
       c.anchor = Anchor.East
       layout(theStoreClearButton) = c

       
      // Store label and bbObj
      val labelbb = new Label("currently empty") {
         font = Styles.secondaryFont
         foreground = Color.GRAY
         opaque = false
      }

      val bbObj = new FlowPanel {
         background =  new Color(255, 255, 255)
         opaque = true
         contents += labelbb 
         hGap = 40
         vGap = 30
         border = Swing.EmptyBorder(15,15,15,15)
         minimumSize = new java.awt.Dimension(600, 100)
      }


      c.fill = Fill.Both
      c.anchor = Anchor.Center
      c.gridx = 0
      c.gridy = 1
      c.weightx = 1.0
      c.gridwidth = 2
      val SbbObj = new ScrollPane(bbObj) {
         minimumSize = new java.awt.Dimension(650, 120)
      }
      layout(SbbObj) = c


       val theStoreButtons = new FlowPanel {
          val theTellButton = new Button { text = "Tell" }
          val theGetButton = new Button { text = "Get" }
          val theSTokenText = new Label { text = "si-term: " }
          val theSTokenField = new TextField { columns = 15 
                                               text = "t" }
          val theSDensityText = new Label { text = "multiplicity: " }
          val theSDensityField = new TextField { columns = 10 
                                                 text = "1" }
          contents += theTellButton
          contents += theSTokenText
          contents += theSTokenField
          contents += theSDensityText
          contents += theSDensityField
          contents += theGetButton
          hGap = 40
          vGap = 20
          opaque = false
          border = Swing.EmptyBorder(5,10,5,10) 
       }
       c.fill = Fill.Both
       c.anchor = Anchor.Center
       c.gridx = 0
       c.gridy = 2
       c.weightx = 1.0
       c.gridwidth = 2
       layout(theStoreButtons) = c 

       val theFilterButtons = new FlowPanel {
          val theFilterButton = new Button { text = "Filter" }
          val theUnfilterButton = new Button { text = "Unfilter" }
          val theFilterSearchField = new TextField { columns = 40 
                                               text = "t(?X,3), u(9)" }

          contents += theFilterButton
          contents += theFilterSearchField
          contents += theUnfilterButton
          hGap = 40
	       vGap = 0
          border = Swing.EmptyBorder(5,10,5,10) 
          opaque = false
       }

       c.gridx = 0
       c.gridy = 3
       c.gridwidth = 2
       layout(theFilterButtons) = c


      val warningMessage = new Label("No warning") {
         font = Styles.secondaryFont
         foreground = Color.GRAY
         preferredSize = new java.awt.Dimension(600, 30)
         minimumSize = new java.awt.Dimension(600, 30)
         maximumSize = new java.awt.Dimension(1000, 60)  
         opaque = false
       }
       c.gridx = 0
       c.gridy = 5
       c.gridwidth = 2
       layout(warningMessage) = c

       border = Swing.EmptyBorder(15,0,15,0) 

    }






/* ---------------------------------------------------------------------------------

   Window to create agents
   Buttons are : 
      theCreateAgentButton to create a new agent process

---------------------------------------------------------------------------------- */


   val theCreateAgentButtons = new FlowPanel {

       val theCreateAutoAgentButton = new Button { text = "New Autonomous Agent" }
       val theStrutCreateButtonI = new Label { text = "  " }
       val theCreateInterAgentButton = new Button { text = "New Interactive Agent" }
       val theStrutCreateButtonII = new Label { text = "  " }
       val theCreateInterProcButton = new Button { text = "New Definition(s)" }
       val theStrutCreateButtonIII = new Label { text = "  " }
       val theCreateInterMCButton = new Button { text = "New Model Checker" }
       val theStrutCreateButtonIV = new Label { text = "  " }
       val theCreateInterRuleButton = new Button { text = "New Rule Checker" }
       val theStrutCreateButtonV = new Label { text = "  " }
       val theCreateBachToMcrl2Button = new Button { text = "BachToMcrl2" }
       val theStrutCreateButtonVI = new Label { text = "  " }
       val theCreateProofTranslButton = new Button { text = "Proof Translation" }

      minimumSize = new java.awt.Dimension(900, 100)
      preferredSize = new java.awt.Dimension(900, 100)
      opaque = false

      contents += theCreateInterAgentButton
      contents += theStrutCreateButtonI
      contents += theCreateAutoAgentButton
      contents += theStrutCreateButtonII
      contents += theCreateInterProcButton
      contents += theStrutCreateButtonIII
      contents += theCreateInterMCButton
      contents += theStrutCreateButtonIV
      contents += theCreateInterRuleButton
      contents += theStrutCreateButtonV
      contents += theCreateBachToMcrl2Button
      contents += theStrutCreateButtonVI
      contents += theCreateProofTranslButton
    }



/* --------------------------------------------------------------------------

   Main Window

--------------------------------------------------------------------------- */    

  /* val theStrutPanelI = new FlowPanel {
          background = pink
          hGap = 40
          vGap = 20
          border = Swing.EmptyBorder(5,10,5,10) 
   }

   val theStrutPanelAgButtons = new FlowPanel {
          background = green
          hGap = 40
          vGap = 10
          border = Swing.EmptyBorder(5,5,5,5) 
   }
*/

/*     For a non-tab version         */
/* --------------------------------  */

   def top = new MainFrame {
      title = "The interactive blackboard"
      minimumSize = new java.awt.Dimension(1000, 640)
      preferredSize = new java.awt.Dimension(1000, 640)


      contents = new BoxPanel(Orientation.Vertical) {
         override def paintComponent(g: Graphics2D): Unit = { // Background with a gradient effect defined in utils/Styles
            super.paintComponent(g)
            Styles.LinearGradientLightBlue(g, size.width, size.height)
         }
         opaque = true
         contents += theCurrentStore
         //contents += theStrutPanelI
         contents += theCreateAgentButtons
	      //contents += theStrutPanelAgButtons
         border = Swing.EmptyBorder(30,30,30,30) }
      }


     val abBBContentPage = new BoxPanel(Orientation.Vertical) {
         contents += theCurrentStore
         //contents += theStrutPanelI
         contents += theCreateAgentButtons
         border = Swing.EmptyBorder(10,0,10,0) 
         opaque = false
      }

      val abBBRulesPage = new GridPanel(1, 1) {
                                contents += new Label("Here will come the rules") {
                                     horizontalAlignment = Alignment.Center } }

      val abBBProcessesPage = new GridPanel(1, 1) {
                                contents += new Label("Here will come the processes") {
                                     horizontalAlignment = Alignment.Center } }

      val abTabbedPane = new TabbedPane {
      val theBBPage = new Page("Contents",abBBContentPage)
	   val theRulesPage = new Page("Rules",abBBRulesPage)
	   val theProcessesPage = new Page("Processes",abBBProcessesPage)	   
	   pages += theBBPage
	   pages += theRulesPage
	   pages += theProcessesPage	   
   }


/*    for a tab version    */
/* ----------------------- */

/*
    def top = new MainFrame {
         title = "The interactive blackboard"
         contents = new BorderPanel {
            layout(abTabbedPane) = Center
           }
    }

*/


/* --------------------------------------------------------------------------------

   Reactions to the buttons :

     from the current store window (theCurrentStore) :
          theStoreClearButton, theTellButton, theGetButton,
	  theFilterButton, the UnfilterButton
     from the agent window : 
          theCreateAgentButton

---------------------------------------------------------------------------------- */


   listenTo( theCurrentStore.theStoreClearButton,
             theCurrentStore.theStoreButtons.theTellButton,
             theCurrentStore.theStoreButtons.theGetButton,
             theCurrentStore.theFilterButtons.theFilterButton,
             theCurrentStore.theFilterButtons.theUnfilterButton,
             theCreateAgentButtons.theCreateAutoAgentButton,
             theCreateAgentButtons.theCreateInterAgentButton,
	          theCreateAgentButtons.theCreateInterProcButton,
     	       theCreateAgentButtons.theCreateInterMCButton,
	          theCreateAgentButtons.theCreateInterRuleButton,
             theCreateAgentButtons.theCreateBachToMcrl2Button,
             theCreateAgentButtons.theCreateProofTranslButton)

   reactions += {
     case ButtonClicked(theCurrentStore.theStoreClearButton) => clear_store
     case ButtonClicked(theCurrentStore.theStoreButtons.theTellButton) => tell_on_store
     case ButtonClicked(theCurrentStore.theStoreButtons.theGetButton) => get_from_store
     case ButtonClicked(theCurrentStore.theFilterButtons.theFilterButton) => filter_the_store
     case ButtonClicked(theCurrentStore.theFilterButtons.theUnfilterButton) => unfilter_the_store
     case ButtonClicked(theCreateAgentButtons.theCreateInterAgentButton) => c_n_inter_agent
     case ButtonClicked(theCreateAgentButtons.theCreateAutoAgentButton) => c_n_auto_agent
     case ButtonClicked(theCreateAgentButtons.theCreateInterProcButton) => c_n_proc_agent
     case ButtonClicked(theCreateAgentButtons.theCreateInterMCButton) => c_n_model_checker_agent
     case ButtonClicked(theCreateAgentButtons.theCreateInterRuleButton) => c_n_rule_agent
     case ButtonClicked(theCreateAgentButtons.theCreateBachToMcrl2Button) => c_n_bach_to_mcrl2
     case ButtonClicked(theCreateAgentButtons.theCreateProofTranslButton) => c_n_proof_translation
   }

}



