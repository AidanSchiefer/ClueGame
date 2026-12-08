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
		_controlPanel.setTurnStartedAction(this::showTurnResult);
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
		
		board.makeSuggestion(suggestion);
		_boardPanel.redraw();
		showTurnResult();
	}
	
	private void handleHumanAccusation() {
	    Board board = Board.getInstance();
	    Window window = SwingUtilities.getWindowAncestor(_boardPanel);

	    // The human can accuse only at the start of their own turn.
	    if (!board.canHumanAccuse()) {
	        JOptionPane.showMessageDialog(window,
	                "You can only make an accusation at the start of your turn.",
	                "Cannot Accuse", JOptionPane.WARNING_MESSAGE);
	        return;
	    }

	    // Passing null for the room lets the player choose any room.
	    GuessDialog dialog = new GuessDialog(window, "Make an Accusation", null);
	    Solution accusation = dialog.showDialog();

	    // Canceling returns null and lets the player continue their turn.
	    if (accusation != null) {
	        board.makeAccusation(accusation);
	        showTurnResult();
	    }
	}

	private void showTurnResult() {
	    Board board = Board.getInstance();
	    Player player = board.getCurrentPlayer();
	    Board.AccusationResult accusation = board.getAccusationResult();

	    // An accusation ends the game after the player sees the result.
	    if (accusation != null) {
	        Window window = SwingUtilities.getWindowAncestor(_boardPanel);
	        String name = player.getName();
	        String outcome;

	        if (accusation.correct()) {
	            outcome = player instanceof HumanPlayer
	                    ? "Correct! You win!"
	                    : "Correct! " + name + " wins.";
	        } else {
	            outcome = "Incorrect. You lose.\nThe solution was "
	                    + describe(board.getTheAnswer()) + ".";
	        }

	        JOptionPane.showMessageDialog(window,
	                name + " accused " + describe(accusation.guess()) + ".\n" + outcome,
	                "Game Over", JOptionPane.INFORMATION_MESSAGE);
	        window.dispose();
	        return;
	    }

	    Board.SuggestionResult suggestion = board.getSuggestionResult();
	    if (suggestion == null) {
	        return;
	    }

	    // Display the suggestion and reveal the card only to the player who saw it.
	    _controlPanel.setGuess(describe(suggestion.guess()));
	    if (suggestion.card() == null) {
	        _controlPanel.setGuessResult("No new clue");
	    } else if (player instanceof HumanPlayer) {
	        _controlPanel.setGuessResult(suggestion.disprover().getName()
	                + " showed " + suggestion.card().getCardName());
	        _cardPanel.addSeenCard(suggestion.card(), suggestion.disprover());
	    } else {
	        _controlPanel.setGuessResult("Suggestion disproved by "
	                + suggestion.disprover().getName());
	    }
	}

	// Format the three cards for the control panel and the game-over dialog.
	private String describe(Solution guess) {
	    return guess.getPersonSolution().getCardName()
	            + " in " + guess.getRoomSolution().getCardName()
	            + " with " + guess.getWeaponSolution().getCardName();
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
