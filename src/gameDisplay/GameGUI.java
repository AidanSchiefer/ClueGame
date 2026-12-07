package gameDisplay;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Window;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import javax.swing.JOptionPane;

import clueGame.*;

public class GameGUI extends JPanel{
	// Member variables
	private GameControlPanel _controlPanel;
	private GameCardsPanel _cardPanel;
	private GameDrawPanel _boardPanel;
	
	// Constructor
	public GameGUI(GameControlPanel control, GameCardsPanel cards, GameDrawPanel board) {
		_controlPanel = control;
		_cardPanel = cards;
		_boardPanel = board;
		
		// Hook up the suggestion and accusation actions
		_boardPanel.setRoomEnteredAction(() -> handleHumanSuggestion());
		_controlPanel.setAccusationAction(() -> handleHumanAccusation());
	}
	
	// Method to display the full GUI
	public void displayGUI(GameGUI panel) {
		// Create the JFrame
		JFrame frame = new JFrame("Clue Game");
		
		// Set frame exit condition
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		
		// Set the frame size
		frame.setSize(700, 700);
		
		// Add the components
		frame.add(_boardPanel, BorderLayout.CENTER);
		frame.add(_controlPanel, BorderLayout.SOUTH);
		frame.add(_cardPanel, BorderLayout.EAST);
		
		// Set the frame to visible
		frame.setVisible(true);
		
		// Update the panel
		revalidate();
		repaint();
	}
	
	// Method to handle the human making a suggestion after entering a room
	private void handleHumanSuggestion() {
		// Get the instance of the board
		Board board = Board.getInstance();
		
		// Get the board window
		Window window = SwingUtilities.getWindowAncestor(_boardPanel);
		
		// Find the room the human is in and its card
		Player human = board.getCurrentPlayer();
		
		// Get the humans cell
		BoardCell cell = board.getCell(human.getRow(), human.getColumn());
		
		// Get the room name
		String roomName = board.getRoom(cell).getName();
		Card roomCard = null;
		
		// Find the exact room card
		for (Card card: board.getDeck()) {
			if (card.getCardType() == CardType.ROOM && card.getCardName().equals(roomName)) {
				roomCard = card;
			}
		}
		
		// Show the dialog, a null result means the player cancelled
		GuessDialog dialog = new GuessDialog(window, "Make a Suggestion", roomCard);
		Solution suggestion = dialog.showDialog();
		if (suggestion == null) {
			return;
		}
		
		// Handle the suggestion, same as for the computer players
		Card disproved = board.makeSuggestion(suggestion);
		Player disprover = board.getLastDisprover();
		
		// Show the guess in the control panel
		_controlPanel.setGuess(suggestion.getPersonSolution().getCardName() + ", "
				+ suggestion.getRoomSolution().getCardName() + ", "
				+ suggestion.getWeaponSolution().getCardName());
		
		// Show the result, and record the card the human was shown
		if (disproved == null) {
			_controlPanel.setGuessResult("No one could disprove the suggestion");
		} else {
			_controlPanel.setGuessResult(disprover.getName() + " showed " + disproved.getCardName());
			_cardPanel.addSeenCard(disproved, disprover);
		}
		
		// The suggested person may have moved, so redraw
		_boardPanel.redraw();
	}
	
	// Method to handle the human making an accusation
	private void handleHumanAccusation() {
		Board board = Board.getInstance();
		Window window = SwingUtilities.getWindowAncestor(_boardPanel);
		
		// Accusations are only allowed at the start of the human's turn
		if (!board.canHumanAccuse()) {
			JOptionPane.showMessageDialog(window, "You can only make an accusation at the start of your turn.", "Cannot Accuse", JOptionPane.WARNING_MESSAGE);
			return;
		}
		
		// Show the dialog, a null result means the player cancelled with no penalty
		GuessDialog dialog = new GuessDialog(window, "Make an Accusation", null);
		Solution accusation = dialog.showDialog();
		if (accusation == null) {
			return;
		}
		
		// Check the accusation
		boolean correct = board.checkAccusation(accusation.getPersonSolution(), accusation.getWeaponSolution(), accusation.getRoomSolution());
		
		// Build a description of the real solution
		Solution answer = board.getTheAnswer();
		String answerText = answer.getPersonSolution().getCardName() + " in the " + answer.getRoomSolution().getCardName() + " with the " + answer.getWeaponSolution().getCardName();
		
		// Tell the player whether they won or lost, then end the game
		if (correct) {
			JOptionPane.showMessageDialog(window, "Correct! You win!\nThe solution was " + answerText + ".", "You Win", JOptionPane.INFORMATION_MESSAGE);
		} else {
			JOptionPane.showMessageDialog(window, "Incorrect. You lose.\nThe solution was " + answerText + ".", "You Lose", JOptionPane.INFORMATION_MESSAGE);
		}
		System.exit(0);
	}
	
	// I think we can put the next button logic either in this class or the game control panel class
	
	// Main method for testing
	public static void main(String[] args) {
	    SwingUtilities.invokeLater(() -> {
	        Board board = Board.getInstance();
	        board.setConfigFiles("ClueBoardLayout.csv", "ClueSetup.txt");
	        board.initialize();
	        board.deal();

	        Player human = board.getPlayers().get(0);
	        GameDrawPanel boardDraw = new GameDrawPanel();
	        GameControlPanel control = new GameControlPanel(boardDraw::redraw);
	        GameCardsPanel cards = new GameCardsPanel(human);

	        GameGUI gui = new GameGUI(control, cards, boardDraw);
	        gui.displayGUI(gui);

	        JOptionPane.showMessageDialog(boardDraw, "You are " + human.getName() + ".\nCan you find the solution before the computer players?", "Welcome to Clue", JOptionPane.INFORMATION_MESSAGE);

	        board.startGame();
	        control.showCurrentTurn();
	    });
	}
}
