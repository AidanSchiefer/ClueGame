package gameDisplay;

import java.awt.Dialog;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTextField;

import clueGame.*;

// Dialog popup used for both suggestions (room is fixed) and accusations (room s chosen)
public class GuessDialog extends JDialog{
	// Member variables
	// ArrayLists to hold the cards in the deck, split by type
	private ArrayList<Card> _rooms;
	private ArrayList<Card> _people;
	private ArrayList<Card> _weapons;
	
	// Variables to hold the drop down boxes
	private JComboBox<String> _roomBox;
	private JComboBox<String> _personBox;
	private JComboBox<String> _weaponBox;
	
	// Variable t hold the room card for a suggestion (null for an accusation)
	private Card _fixedRoom;
	
	// The result of the dialog, stays null if the player cancels
	private Solution _solution;
	
	// Constructor - pass null for the room card to let the player choose the room (accusation case)
	public GuessDialog(Window owner, String title, Card fixedRoom) {
		// Make the dialog modal so the game waits until it is closed
		super(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
		
		_fixedRoom = fixedRoom;
		_solution = null;
		
		// Instantiate the split card decks
		_rooms = new ArrayList<Card>();
		_people = new ArrayList<Card>();
		_weapons = new ArrayList<Card>();
		
		// Loop through all cards and split each type into sub-decks
		for (Card card: Board.getInstance().getDeck()) {
			if (card.getCardType() == CardType.ROOM) {
				_rooms.add(card);
			}
			else if (card.getCardType() == CardType.PERSON) {
				_people.add(card);
			}
			else {
				_weapons.add(card);
			}
		}
		
		// Set the grid layout: 4 rows, 2 columns
		setLayout(new GridLayout(4, 2));
		
		// Create the room Room row
		if (_fixedRoom != null) {
			// Suggestion being made, show the room the player is in
			add(new JLabel("Current Room"));
			JTextField roomField = new JTextField(_fixedRoom.getCardName());
			roomField.setEditable(false);
			add(roomField);
		}
		else {
			// Accusation is being made, let the player pick the room
			add(new JLabel("Room"));
			_roomBox = makeBox(_rooms);
			add(_roomBox);
		}
		
		// Create the  Person row
		add(new JLabel("Person"));
		_personBox = makeBox(_people);
		add(_personBox);
		
		// Create the Weapon row
		add(new JLabel("Weapon"));
		_weaponBox = makeBox(_weapons);
		add(_weaponBox);
		
		// Create the submit button
		JButton submitButton = new JButton("Submit");
		submitButton.addActionListenener(event -> submit());
		add(submitButton);
		
		// Create the cancel button
		JButton cancelButton = new JButton("Cancel");
		cancelButton.addActionListener(event -> dispose());
		add(cancelButton);
		
		// Size the dialog box and center it over the owner
		setSize(300, 150);
		setLocationRelativeTo(owner);
	}
	
	// Helper method to create a drop down box form a list of cards
	private JComboBox<String> makeBox(ArrayList<Card> cards){
		// Create a temporary box
		JComboBox<String> box = new JComboBox<String>();
		
		// Loop through the cards in the list and add it to the box
		for (Card card: cards) {
			box.addItem(card.getCardName());
		}
		
		return box;
	}
	
	// Helper method to build the solution from the selections and close the dialog
	private void submit() {
		// Get the room card
		Card room;
		if (_fixedRoom != null) {
			// Get the already defined room
			room = _fixedRoom;
		}
		else {
			// Get the room selected by the user
			room = _rooms.get(_roomBox.getSelectedIndex());
		}
		
		// Get the person and weapons cards selected by the player
		Card person = _people.get(_personBox.getSelectedIndex());
		Card weapon = _weapons.get(_weaponBox.getSelectedIndex());
		
		// Create a new solution, then close the dialog
		_solution = new Solution(room, person, weapon);
		dispose();
	}
	
	// Show the dialog and wait for the player. Returns null if the player cancelled
	public Solution showDialog() {
		setVisible(true);
		return _solution;
	}
}
