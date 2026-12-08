package tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import clueGame.*;
import gameDisplay.GuessDialog;

public class SuggestionAccusationTest {
	// Member variables
	private Board board;
	
	// Setup method
	@BeforeEach
	public void setUp() {
		// Load the board fresh for every test
		board = Board.getInstance();
		board.setConfigFiles("ClueBoardLayout.csv", "ClueSetup.txt");
		board.initialize();
		
		// Deal the cards so there is an answer
		board.deal();
		
		// Start the humans turn
		board.startGame();
	}
	
	
	// ----- Suggestions Tests -----
	
	// Test the suggested person is moved into the suggester's room
	@Test
	public void testSuggestedPlayerMovesToSuggester() {
		// Get the players
		ArrayList<Player> players = board.getPlayers();
		
		// Extract the current player, a suggested player, and a bystander player
		Player suggester = board.getCurrentPlayer();
		Player suggested = players.get(1);
		Player bystander = players.get(2);
		
		// Remember where the bystander is standing
		int bystanderRow = bystander.getRow();
		int bystanderCol = bystander.getColumn();
		
		// Assert that the suggested player has to move
		assumeTrue(suggested.getRow() != suggester.getRow() || suggested.getColumn() != suggester.getColumn());
		
		// Get the person card
		Card personCard = findPersonCard(suggested.getName());
		assertNotNull(personCard, "No person card matches the player name " + suggested.getName());
		
		// Put the suggester in the room named on the suggestion card.
		Card roomCard = findCard(CardType.ROOM, 0);
		BoardCell room = board.getRoom('K').getCenterCell();
		suggester.setLocation(room.getRow(), room.getColumn());
		board.makeSuggestion(new Solution(roomCard, personCard, findCard(CardType.WEAPON, 0)));
		
		// Test that the suggested player is now with the suggester
		assertEquals(suggester.getRow(), suggested.getRow());
		assertEquals(suggester.getColumn(), suggested.getColumn());
		
		// Test that nobody else (the bystander) moved
		assertEquals(bystanderRow, bystander.getRow());
		assertEquals(bystanderCol, bystander.getColumn());
	}
	
	// Test that a suggestion that another player can disprove returns that card and remembers who showed it
	@Test
	public void testSuggestionDisproved() {
		// Clear all hands
		clearHands();
		
		// Get room, person, and weapon cards
		Card room = findCard(CardType.ROOM, 0);
		Card person = findCard(CardType.PERSON, 0);
		Card weapon = findCard(CardType.WEAPON, 0);
		
		// Give player 2 (the disprover) the weapon
		Player disprover = board.getPlayers().get(2);
		disprover.updateHand(weapon);
		
		// Create a suggestion and store the result
		Card result = board.makeSuggestion(new Solution(room, person, weapon));
		
		// Assert that the weapon and the result are the same
		assertSame(weapon, result);
		
		// Assert that player 2 and the last disprover are the same
		assertSame(disprover, board.getLastDisprover());
	}
	
	// Test that a suggestion nobody can disprove returns null and that there is no disprover
	@Test
	public void testSuggestionNotDisproved() {
		// Clear all players hands
		clearHands();
		
		// Create a random suggestion result that can't (won't) be disproved
		Card result = board.makeSuggestion(new Solution(findCard(CardType.ROOM, 0), findCard(CardType.PERSON, 0), findCard(CardType.WEAPON, 0)));
		
		// Assert that the result and the last disprover are null
		assertNull(result);
		assertNull(board.getLastDisprover());
	}
	
	// ----- Accusation Tests -----
	
	// Test that the human can accuse at the start of their turn, but not after moving
	@Test
	public void testCanHumanAccuseOnlyBeforeMoving() {
		assumeFalse(board.getTargets().isEmpty());
		
		// Start the humans turn
		assertTrue(board.getCurrentPlayer() instanceof HumanPlayer);
		assertTrue(board.canHumanAccuse());
		
		// After the human moves, test that accusing is no longer allowed
		board.handleClick(board.getTargets().iterator().next());
		assertFalse(board.canHumanAccuse());
		
		// On a computer player's turn, test that it is not allowed for the human to accuse
		assertTrue(board.nextTurn());
		assertFalse(board.canHumanAccuse());
	}
	
	// Test that the correct accusation is accepted
	@Test
	public void testCorrectAccusation() {
		// Get the answer
		Solution answer = board.getTheAnswer();
		
		assertTrue(board.checkAccusation(answer.getPersonSolution(), answer.getWeaponSolution(), answer.getRoomSolution()));
	}
	
	// Test that an accusation with any one wrong card is rejected
	@Test
	public void testIncorrectAccusation() {
		// Get the solution
		Solution answer = board.getTheAnswer();
		
		// Get the individual solution cards
		Card person = answer.getPersonSolution();
		Card weapon = answer.getWeaponSolution();
		Card room = answer.getRoomSolution();
		
		// Assert that one wrong card leads to an incorrect accusation
		assertFalse(board.checkAccusation(otherCard(CardType.PERSON, person), weapon, room));
		assertFalse(board.checkAccusation(person, otherCard(CardType.WEAPON, weapon), room));
		assertFalse(board.checkAccusation(person, weapon, otherCard(CardType.ROOM, room)));
	}
	
	
	// ----- GuessDialog Tests -----
	
	// Test that canceling returns no solution
	@Test
	@Timeout(15)
	public void testSuggestionDialogCancel() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		
		// Create a test GuessDialog 
		GuessDialog dialog = makeDialog("Make a Suggestion", findCard(CardType.ROOM, 0));
		
		// Assert that the cancel behavior returns null
		assertNull(runDialog(dialog, "Cancel", 1, 1));
	}
	
	// Test that canceling returns no solution
	@Test
	@Timeout(15)
	public void testAccusationDialogCancel() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		
		// Create a test GuessDialog
		GuessDialog dialog = makeDialog("Make an Accusation", null);
		
		// Assert that canceling the accusation returns null
		assertNull(runDialog(dialog, "Cancel"));
	}
	
	// ----- Helper Methods -----
	
	// Helper method to get the nth card of a type from the deck
	private Card findCard(CardType type, int index) {
		int count = 0;
		
		// Loop through the deck to find the nth card of a certain type
		for (Card card: board.getDeck()) {
			if (card.getCardType() == type) {
				if (count == index) {
					return card;
				}
				count++;
			}
		}
		
		return null;
	}
	
	// Helper method to find the person card with a given name
	private Card findPersonCard(String name) {
		// Loop through the deck
		for (Card card: board.getDeck()){
			if (card.getCardType() == CardType.PERSON && card.getCardName().equals(name)) {
				return card;
			}
		}
		
		return null;
	}
	
	// Helper method to remove every card from every player's hand
	private void clearHands() {
		// Loop through every player
		for (Player player: board.getPlayers()) {
			player.getHand().clear();
		}
	}
	
	// Helper method to find a card of a given type that is not the excluded card
	private Card otherCard(CardType type, Card exclude) {
		// Loop through the deck
		for (Card card: board.getDeck()) {
			// If the current card matches the type and is not the excluded card, return that card
			if (card.getCardType() == type && card != exclude) {
				return card;
			}
		}
		
		return null;
	}
	
	// Helper method to create the dialog on the event thread without showing it
	private GuessDialog makeDialog(String title, Card room) throws Exception {
		// Create a holder for the GuessDialog
		GuessDialog[] holder = new GuessDialog[1];
		
		SwingUtilities.invokeAndWait(() -> holder[0] = new GuessDialog(null, title, room));
		
		return holder[0];
	}
	
	// Helper method to Show the modal dialog, then select drop-down items and click a button from the event thread
	private Solution runDialog(GuessDialog dialog, String buttonText, int... selections) {
		List<JComboBox<?>> combos = findCombos(dialog);
		
		// Find the button to click
		JButton target = null;
		for (JButton button: findButtons(dialog)) {
			if (button.getText().equals(buttonText)) {
				target = button;
			}
		}
		assertNotNull(target, "No button named " + buttonText);
		final JButton clickButton = target;
		
		// The dialog blocks, so a timer makes the selections and clicks the button shortly after it appears
		Timer timer = new Timer(300, event -> {
			for (int i = 0; i < selections.length; i++) {
				combos.get(i).setSelectedIndex(selections[i]);
			}
			clickButton.doClick();
		});
		timer.setRepeats(false);
		timer.start();
		
		return dialog.showDialog();
	}
	
	// Helper method to find all of the drop-down boxes in the dialog, in the order they were added
	private List<JComboBox<?>> findCombos(GuessDialog dialog) {
		List<JComboBox<?>> combos = new ArrayList<>();
		List<JButton> buttons = new ArrayList<>();
		collect(dialog.getContentPane(), combos, buttons);
		return combos;
	}
	
	// Helper method to find all of the buttons in the dialog
	private List<JButton> findButtons(GuessDialog dialog) {
		List<JComboBox<?>> combos = new ArrayList<>();
		List<JButton> buttons = new ArrayList<>();
		collect(dialog.getContentPane(), combos, buttons);
		return buttons;
	}
	
	// Helper method to find components without adding test-only getters to the GUI
		private void collect(Container container, List<JComboBox<?>> combos, List<JButton> buttons) {
			for (Component component : container.getComponents()) {
				if (component instanceof JComboBox) {
					combos.add((JComboBox<?>) component);
				} else if (component instanceof JButton) {
					buttons.add((JButton) component);
				} else if (component instanceof Container) {
					collect((Container) component, combos, buttons);
				}
			}
		}
}
