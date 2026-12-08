package clueGame;

import java.util.Map;
import java.util.Random;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;


public class Board {

	// Member variables
	// Variables to hold the name of the config files
	private String _clueLayoutCSV, _clueSetupTXT;
	// Number of rows and columns 
	private int _numRows, _numColumns;
	// Set that contains target cells and the visited cells
	private Set<BoardCell> _targetCells, _visited;
	// Grid for the board
	private BoardCell[][] _board;
	// Map for the rooms
	private Map<Character, Room> _roomMap;
	// Variable to hold the solution
	private Solution _theAnswer;
	// Member ArrayList to hold the players
	private ArrayList<Player> _players;
	// Member ArrayList to hold the deck
	private ArrayList<Card> _deck;
	// Player variable to track the last disprover
	private Player _lastDisprover;
	
	private final Random _dice = new Random();
	private int _currentPlayerIndex = -1;
	private int _currentRoll;
	private boolean _turnFinished = true;

	// variable and methods used for singleton pattern
	private static Board theInstance = new Board();
	
	private final Set<Player> _movedBySuggestion = new HashSet<>();
	private final Map<ComputerPlayer, Solution> _pendingAccusations = new HashMap<>();
	private SuggestionResult _suggestionResult;
	private AccusationResult _accusationResult;

	public record SuggestionResult(Solution guess, Card card, Player disprover) {}
	public record AccusationResult(Solution guess, boolean correct) {}

	// constructor is private to ensure only one can be created
	private Board() {
		super() ;
	}

	// this method returns the only Board
	public static Board getInstance() {
		return theInstance;
	}

	// Method to set the configuration files
	public void setConfigFiles(String layoutCsv, String setupTxt) {
		_clueLayoutCSV = layoutCsv;
		_clueSetupTXT = setupTxt;
	}

	// Method to load the setup config
	public void loadSetupConfig() throws FileNotFoundException, BadConfigFormatException {

		// Reset the room map each time the setup file is loaded
		_roomMap = new HashMap<>();
		
		// Create a human player counter
		int humanPlayerCounter = 0;

		try (Scanner scanner = new Scanner(new File("data", _clueSetupTXT))) {
			// Loop through the file until you reach the end
			while (scanner.hasNextLine()) {
				
				// Extract the entire line and trim any unnecessary things
				String line = scanner.nextLine().trim();

				// Skip comments and empty lines
				if (line.isEmpty() || line.startsWith("//")) {
					continue;
				}

				// Separate the entry into its type, name, and initial
				String[] parts = line.split(",", -1);

				// If the part does not contain 3 pieces, throw the BadConfigFormatException
//				if (parts.length != 3) {
//					throw new BadConfigFormatException("Setup entries must have three values: " + line);
//				}

				// Extract the three pieces of the config (Type, Name, Initial)
				String type = parts[0].trim();
				String name = parts[1].trim();
				String symbol = parts[2].trim();
				
				// Only Room, HPlayer, CPlayer, Weapon and Space are valid setup types
				if (!type.equals("Room") && !type.equals("Space") && !type.equals("HPlayer") && !type.equals("CPlayer") && !type.equals("Weapon")) {
					throw new BadConfigFormatException( "Unknown setup type: " + type);
				}
				
				// Check if the type is a human player
				if (type.equals("HPlayer")) {
					// Check if parts[3] and parts[4] are null, Throw if so
					if (parts[3] == null || parts[4] == null) {
						throw new BadConfigFormatException("Invalid setup for human player: missing row and column fields");
					}
					
					// Change the symbol variable to be color
					String color = symbol;
					
					// Extract the row and column
					int row = Integer.parseInt(parts[3].trim());
					int column = Integer.parseInt(parts[4].trim());
					
					// Add the human player to the players list
					_players.add(new HumanPlayer(name, color, row, column));
					
					// Add the player to the deck as a card
					_deck.add(new Card(name, CardType.PERSON));
					
					// Increase the human player counter
					humanPlayerCounter++;
				}
				// Check if the type is a computer player
				else if (type.equals("CPlayer")) {
					// Check if parts[3] and parts[4] are null, Throw if so
					if (parts[3] == null || parts[4] == null) {
						throw new BadConfigFormatException("Invalid setup for computer player: missing row and column fields");
					}
					
					// Change the symbol variable to be color
					String color = symbol;
					
					// Extract the row and column
					int row = Integer.parseInt(parts[3].trim());
					int column = Integer.parseInt(parts[4].trim());
					
					// Add the computer player to the players list
					_players.add(new ComputerPlayer(name, color, row, column));
					
					// Add the player to the deck as a card
					_deck.add(new Card(name, CardType.PERSON));
				}
				// Check if the type is a weapon
				else if (type.equals("Weapon")) {
					// Add the weapon to the deck as a card
					_deck.add(new Card(name, CardType.WEAPON));
				} 
				// Else, the input is a room
				else {
					// Each entry needs a name and a single-character initial
					if (name.isEmpty() || symbol.length() != 1) {
						throw new BadConfigFormatException("Invalid room name or initial: " + line);
					}
					
					// Extract the initial
					char initial = symbol.charAt(0);
	
					// Different rooms cannot use the same initial
					if (_roomMap.containsKey(initial)) {
						throw new BadConfigFormatException("Duplicate room initial: " + initial);
					}
	
					// Store the room using its initial as the key
					_roomMap.put(initial, new Room(name));
					
					// Only real rooms become cards
					if (type.equals("Room")) {
						_deck.add(new Card(name, CardType.ROOM));
					}
				}
			}
		}
		// If the room map is empty, throw a BadConfigFormatException
		if (_roomMap.isEmpty()) {
			throw new BadConfigFormatException("The setup file contains no rooms or spaces.");
		}
		
		// If the human player counter is over 1, throw a BadConfigFormatException
		if (humanPlayerCounter > 1) {
			throw new BadConfigFormatException("There is more than one human player");
		}
	}


	// Method to set up the layout config
	public void loadLayoutConfig()
			throws FileNotFoundException, BadConfigFormatException {

		// The setup file defines the initials used in the layout
		if (_roomMap == null || _roomMap.isEmpty()) {
			throw new BadConfigFormatException("Load the setup file before the layout file.");
		}

		// Store the rows so we can determine the grid dimensions
		List<String[]> rows = new ArrayList<>();

		try (Scanner scanner = new Scanner(new File("data", _clueLayoutCSV))) {

			// Loop through the file until you reach the end
			while (scanner.hasNextLine()) {
				// Extract the entire line and trim any excess
				String line = scanner.nextLine().trim();

				// Check to make sure that the line isn't empty
				if (line.isEmpty()) {
					throw new BadConfigFormatException("The layout contains an empty row.");
				}

				// Split the input into three parts
				String[] cells = line.split(",", -1);

				// Every row must contain the same number of columns
				if (!rows.isEmpty() && cells.length != rows.get(0).length) {
					throw new BadConfigFormatException("All layout rows must have the same number of columns.");
				}

				// Add the cell to the row ArrayList
				rows.add(cells);
			}
		}

		// If there are no rows in the list, throw an exception
		if (rows.isEmpty()) {
			throw new BadConfigFormatException("The layout file is empty.");
		}

		// Create the grid using the dimensions read from the file
		_numRows = rows.size();
		_numColumns = rows.get(0).length;
		_board = new BoardCell[_numRows][_numColumns];

		// Clear room references from any previously loaded layout
		for (Room room : _roomMap.values()) {
			room.setCenterCell(null);
			room.setLabelCell(null);
		}

		// Assign each cell in the board its corresponding value
		for (int row = 0; row < _numRows; row++) {
			for (int col = 0; col < _numColumns; col++) {
				String entry = rows.get(row)[col].trim();

				// Entries contain an initial and an optional modifier
				if (entry.isEmpty() || entry.length() > 2) {
					throw new BadConfigFormatException("Invalid layout entry at " + row + ", " + col + ": " + entry);
				}

				// Extract the initial of the cell
				char initial = entry.charAt(0);
				Room room = _roomMap.get(initial);

				// Every initial must appear in the setup file
				if (room == null) {
					throw new BadConfigFormatException("Unknown room initial: " + initial);
				}

				BoardCell cell = new BoardCell(row, col);
				cell.setInitial(initial);
				cell.setRoom(initial != 'W' && initial != 'X');
				_board[row][col] = cell;

				// A single-character entry has no additional properties
				if (entry.length() == 1) {
					continue;
				}

				char modifier = entry.charAt(1);

				// Interpret doorway, label, center, and passage markers
				switch (modifier) {
				case '^':
					cell.setDoorDirection(DoorDirection.UP);
					break;

				case 'v':
					cell.setDoorDirection(DoorDirection.DOWN);
					break;

				case '<':
					cell.setDoorDirection(DoorDirection.LEFT);
					break;

				case '>':
					cell.setDoorDirection(DoorDirection.RIGHT);
					break;

				case '#':
					// Each room can have only one label cell
					if (room.getLabelCell() != null) {
						throw new BadConfigFormatException("Multiple label cells for " + room.getName());
					}

					cell.setLabel(true);
					room.setLabelCell(cell);
					break;

				case '*':
					// Each room can have only one center cell
					if (room.getCenterCell() != null) {
						throw new BadConfigFormatException("Multiple center cells for " + room.getName());
					}

					cell.setRoomCenter(true);
					room.setCenterCell(cell);
					break;

				default:
					// Other valid room initials indicate secret passages
					if (!_roomMap.containsKey(modifier) || modifier == 'W' || modifier == 'X') {
						throw new BadConfigFormatException("Invalid secret passage destination: " + modifier);
					}

					cell.setSecretPassage(modifier);
					break;
				}

				// Doorway markers belong on walkway cells
				if (cell.isDoorway() && initial != 'W') {
					throw new BadConfigFormatException("Doorways must be marked on walkway cells.");
				}

				// Labels, centers, and passages belong inside rooms
				if ((cell.isLabel() || cell.isRoomCenter() || cell.getSecretPassage() != '\0') && (initial == 'W' || initial == 'X')) {
					throw new BadConfigFormatException("Room markers must be inside rooms.");
				}
			}
		}
	}

	/*
	 * initialize the board (since we are using singleton pattern)
	 */
	public void initialize() {
		
		_movedBySuggestion.clear();
		_pendingAccusations.clear();
		_suggestionResult = null;
		_accusationResult = null;
		_lastDisprover = null;
		_theAnswer = null;
		
		_currentPlayerIndex = -1;
		_currentRoll = 0;
		_turnFinished = true;
		// Reset movement data for the newly loaded board
		_targetCells = new HashSet<>();
		_visited = new HashSet<>();
		_players = new ArrayList<Player>();
		_deck = new ArrayList<Card>();

		// Clear the previous grid and dimensions
		_board = null;
		_numRows = 0;
		_numColumns = 0;

		try {
			// Call loadSetupConfig and loadLayoutConfig
			loadSetupConfig();
			loadLayoutConfig();
			calculateAdjacencies();
		}
		catch (FileNotFoundException | BadConfigFormatException e) {
			// Display a useful message if initialization fails
			System.err.println(
					"Unable to initialize board: " + e.getMessage());
		}
	}

	// Method to calculate legal targets for a move from startCell of length pathLength
	public void calcTargets(BoardCell startCell, int pathLength) {
		// Clear out the target and visited lists
		_targetCells.clear();
		_visited.clear();

		// Add the starting cell to the visited list so we can't re-enter it
		_visited.add(startCell);

		// Call findAllTargets with the starting cell
		findAllTargets(startCell, pathLength);

		// Once the recursion tree has finished executing, remove the starting cell from the visited list
		_visited.remove(startCell);
	}

	private void findAllTargets(BoardCell thisCell, int pathLength) {
		// Get the adjacency list from the startCell
		Set<BoardCell> adjList = thisCell.getAdjList();

		// Loop through each cell in the adjacency list
		for (BoardCell adjCell: adjList) {
			// Skip visited cells and occupied walkways; rooms can hold multiple players.
			if (_visited.contains(adjCell) || (adjCell.getOccupied() && !adjCell.isRoom())) {
				continue;
			}

			// Add the current adjCell to the visited list
			_visited.add(adjCell);

			// If numSteps == 1 or is a room. add adjCell to targets
			if (pathLength == 1 || adjCell.isRoom()) {
				_targetCells.add(adjCell);
			}
			// else, call findAllTargets with adjCell, numSteps - 1
			else {
				findAllTargets(adjCell, pathLength - 1);
			}

			// Remove adjCell from the visited list
			_visited.remove(adjCell);
		}
	}

	// Getter method that returns the cell at the board at row, col
	public BoardCell getCell(int row, int col) {
		return _board[row][col];
	}

	// Gets the targets last created by calcTargets
	public Set<BoardCell> getTargets(){
		return _targetCells;
	}

	// Method to return the adjacency list for a given cell
	public Set<BoardCell> getAdjList(int row, int col) {
		return _board[row][col].getAdjList();
	}

	// Getter method to get number of rows
	public int getNumRows() {
		return _numRows;
	}

	// Getter method to get number of columns
	public int getNumColumns() {
		return _numColumns;
	}

	// Getter method that returns the room object if it corresponds to the parameter char
	public Room getRoom(char symbol) {
		// Return the desired room based off of symbol
		return _roomMap.get(symbol);
	}

	// Getter method that returns the room object if it corresponds to the parameter char
	public Room getRoom(BoardCell cell) {
		// Return the desired room based off of symbol
		return _roomMap.get(cell.getInitial());
	}
	
	// Getter method to get the number of rooms and spaces in the setup
	public int getNumRooms() {
		return _roomMap.size();
	}

	// Build movement connections after every cell and room center is loaded.
	private void calculateAdjacencies() {
		for (int row = 0; row < _numRows; row++) {
			for (int col = 0; col < _numColumns; col++) {
				BoardCell cell = getCell(row, col);

				if (cell.getInitial() == 'W') {
					addWalkwayNeighbor(cell, row - 1, col);
					addWalkwayNeighbor(cell, row + 1, col);
					addWalkwayNeighbor(cell, row, col - 1);
					addWalkwayNeighbor(cell, row, col + 1);

					if (cell.isDoorway()) {
						connectDoorToRoom(cell);
					}
				}

				if (cell.getSecretPassage() != '\0') {
					BoardCell source = getRoom(cell).getCenterCell();
					BoardCell destination =
						getRoom(cell.getSecretPassage()).getCenterCell();
					source.addAdjacency(destination);
				}
			}
		}
	}

	// Add an orthogonal neighbor only when it is an in-bounds walkway.
	private void addWalkwayNeighbor(BoardCell cell, int row, int col) {
		if (row < 0 || row >= _numRows || col < 0 || col >= _numColumns) {
			return;
		}

		BoardCell neighbor = getCell(row, col);
		if (neighbor.getInitial() == 'W') {
			cell.addAdjacency(neighbor);
		}
	}

	// The arrow identifies the room; movement uses its center, not its wall cell.
	private void connectDoorToRoom(BoardCell door) {
		int row = door.getRow();
		int col = door.getColumn();

		switch (door.getDoorDirection()) {
		case UP:
			row--;
			break;
		case DOWN:
			row++;
			break;
		case LEFT:
			col--;
			break;
		case RIGHT:
			col++;
			break;
		default:
			return;
		}

		BoardCell center = getRoom(getCell(row, col)).getCenterCell();
		door.addAdjacency(center);
		center.addAdjacency(door);
	}
	
	// Deal cards method
	public void deal() {
		// Create new lists to break the deck into rooms, players, and weapon decks
		ArrayList<Card> roomDeck = new ArrayList<Card>();
		ArrayList<Card> playerDeck = new ArrayList<Card>();
		ArrayList<Card> weaponsDeck = new ArrayList<Card>();
		
		// Loop through the deck and add corresponding cards to the new lists
		for (Card card: _deck) {
			if (card.getCardType() == CardType.ROOM) {
				roomDeck.add(card);
			}
			else if (card.getCardType() == CardType.PERSON) {
				playerDeck.add(card);
			}
			else if (card.getCardType() == CardType.WEAPON) {
				weaponsDeck.add(card);
			}
			else {
				System.out.println("DEAL ERROR: THIS SHOULD NOT HAPPEN, SOMETHING IS WRONG");
			}
		}
		
		// Deal the solution using random
		Random roomRand = new Random();
		Random playerRand = new Random();
		Random weaponRand = new Random();
		
		// Create indexes to randomly choose a random card from each sub-deck
		int randIndexRoom = roomRand.nextInt(roomDeck.size());
		int randIndexPlayer = playerRand.nextInt(playerDeck.size());
		int randIndexWeapon = weaponRand.nextInt(weaponsDeck.size());
		
		// Create card objects
		Card solutionRoom = roomDeck.get(randIndexRoom);
		Card solutionPlayer = playerDeck.get(randIndexPlayer);
		Card solutionWeapon = weaponsDeck.get(randIndexWeapon);
		
		// Instantiate the solution object
		_theAnswer = new Solution(solutionRoom, solutionPlayer, solutionWeapon);
		
		// Remove the dealt cards from the sub-decks
		roomDeck.remove(randIndexRoom);
		playerDeck.remove(randIndexPlayer);
		weaponsDeck.remove(randIndexWeapon);
		
		// Combine the sub-decks into a large sub-deck
		ArrayList<Card> combinedDealDeck = new ArrayList<Card>(roomDeck);
		combinedDealDeck.addAll(playerDeck);
		combinedDealDeck.addAll(weaponsDeck);
		
		// Deal the players using random
		// Loop through the players in the list
		
		// Shuffle the combined deck using collections shuffle method
		Collections.shuffle(combinedDealDeck);
		
		// Create a counter
		int i = 0;
		
		// Loop until the combined deck is empty
		while (!combinedDealDeck.isEmpty()) {
			// Update the players hand without looping through the list
			_players.get(i % _players.size()).updateHand(combinedDealDeck.remove(0));
			
			// Increment the counter
			i++;
		}
	}
	
	// Getter method for the player list
	public ArrayList<Player> getPlayers(){
		return _players;
	}
	
	// Getter method for the deck
	public ArrayList<Card> getDeck(){
		return _deck;
	}
	
	// Getter method for the answer
	public Solution getTheAnswer() {
		return _theAnswer;
	}
	
	// Method to check an accusation
	public boolean checkAccusation(Card player, Card weapon, Card room) {
	    return _theAnswer.getPersonSolution() == player && _theAnswer.getWeaponSolution() == weapon && _theAnswer.getRoomSolution() == room;
	}
	
	// Overloaded handleSuggestion method to start from player one
	public Card handleSuggestion(Card player, Card weapon, Card room) {
		return handleSuggestion(player, weapon, room, -1);
	}
	
	// Method to handle a suggestion
	public Card handleSuggestion(Card player, Card weapon, Card room, int suggesterIndex) {
		_lastDisprover = null;
		
		// Loop through all of the players, starting with the player after the suggester
		for (int i = 1; i <= _players.size(); i++) {
			// Calculate the player index
			int currentIndex = (suggesterIndex + i) % _players.size();
			
			// A suggester cannot disprove themself
			if (currentIndex == suggesterIndex) {
				continue;
			}
			
			// See if the current player can dispute their suggestion
			Card disputedCard = _players.get(currentIndex).disproveSuggestion(player, weapon, room);
			
			// If the player returned a card that can be disputed, return that card
			if (disputedCard != null) {
				// Set the last disprover
				_lastDisprover = _players.get(currentIndex);
				return disputedCard;
			}
		}
		// Return null if no player can dispute
		return null;
	}
	
	// Mark the starting positions before calculating the first player's targets.
	public void startGame() {
	    if (_players.isEmpty()) {
	        return;
	    }

	    for (Player player : _players) {
	        getCell(player.getRow(), player.getColumn()).setOccupied(true);
	    }

	    _currentPlayerIndex = 0;
	    beginTurn();
	}

	public boolean nextTurn() {
	    if (_currentPlayerIndex < 0 || !_turnFinished || _accusationResult != null) {
	        return false;
	    }

	    _currentPlayerIndex = (_currentPlayerIndex + 1) % _players.size();
	    beginTurn();
	    return true;
	}

	private void beginTurn() {
	    Player player = getCurrentPlayer();
	    _suggestionResult = null;
	    _turnFinished = true;

	    // Try an undisproved guess from the computer's previous turn before moving.
	    if (player instanceof ComputerPlayer computer) {
	        Solution accusation = _pendingAccusations.remove(computer);
	        if (accusation != null) {
	            _currentRoll = 0;
	            makeAccusation(accusation);
	            return;
	        }
	    }

	    _currentRoll = _dice.nextInt(6) + 1;
	    BoardCell start = getCell(player.getRow(), player.getColumn());
	    calcTargets(start, _currentRoll);

	    // A player moved by a suggestion can stay on their next turn.
	    if (_movedBySuggestion.remove(player)) {
	        _targetCells.add(start);
	    }

	    if (_targetCells.isEmpty()) {
	        return;
	    }

	    if (player instanceof ComputerPlayer computer) {
	        BoardCell target = computer.selectTarget(_targetCells);
	        computer.setLocation(target.getRow(), target.getColumn());
	        if (target.isRoom() && _theAnswer != null) {
	            makeSuggestion(computer.createSuggestion());
	        }
	    } else {
	        _turnFinished = false;
	    }
	}

	public Player getCurrentPlayer() {
	    return _currentPlayerIndex < 0 ? null : _players.get(_currentPlayerIndex);
	}

	public int getCurrentRoll() {
	    return _currentRoll;
	}

	public boolean isTurnFinished() {
	    return _turnFinished;
	}

	// A room click resolves to the same center used by the target search.
	private BoardCell getMoveTarget(BoardCell cell) {
	    return cell != null && cell.isRoom() ? getRoom(cell).getCenterCell() : cell;
	}

	public boolean isHumanTarget(BoardCell cell) {
	    return !_turnFinished && _targetCells.contains(getMoveTarget(cell));
	}

	public boolean handleClick(BoardCell cell) {
	    if (!isHumanTarget(cell)) {
	        return false;
	    }

	    BoardCell target = getMoveTarget(cell);
	    getCurrentPlayer().setLocation(target.getRow(), target.getColumn());
	    _turnFinished = true;
	    return true;
	}
	
	// Getter method for the player who disproved the last suggestion (null if nobody did)
	public Player getLastDisprover() {
		return _lastDisprover;
	}
	
	public Card makeSuggestion(Solution suggestion) {
	    Player suggester = getCurrentPlayer();
	    Card person = suggestion.getPersonSolution();
	    Card room = suggestion.getRoomSolution();
	    Card weapon = suggestion.getWeaponSolution();

	    BoardCell destination = _roomMap.values().stream()
	            .filter(candidate -> candidate.getName().equals(room.getCardName()))
	            .findFirst().orElseThrow().getCenterCell();

	    for (Player player : _players) {
	        if (player.getName().equals(person.getCardName())) {
	            if (getCell(player.getRow(), player.getColumn()) != destination) {
	                player.setLocation(destination.getRow(), destination.getColumn());
	                if (player != suggester) {
	                    _movedBySuggestion.add(player);
	                }
	            }
	            break;
	        }
	    }

	    Card disprovingCard = handleSuggestion(person, weapon, room, _currentPlayerIndex);
	    _suggestionResult = new SuggestionResult(suggestion, disprovingCard, _lastDisprover);

	    if (suggester instanceof ComputerPlayer computer) {
	        if (disprovingCard != null) {
	            computer.updateSeen(disprovingCard);
	        } else if (!computer.getHand().contains(room)
	                && !computer.getHand().contains(person)
	                && !computer.getHand().contains(weapon)) {
	            _pendingAccusations.put(computer, suggestion);
	        }
	    }

	    return disprovingCard;
	}

	public SuggestionResult getSuggestionResult() {
	    return _suggestionResult;
	}

	public AccusationResult getAccusationResult() {
	    return _accusationResult;
	}

	public void makeAccusation(Solution guess) {
	    boolean correct = checkAccusation(
	            guess.getPersonSolution(), guess.getWeaponSolution(), guess.getRoomSolution());
	    _accusationResult = new AccusationResult(guess, correct);
	    _turnFinished = true;
	    _targetCells.clear();
	}

	public boolean canHumanAccuse() {
	    return _accusationResult == null && getCurrentPlayer() instanceof HumanPlayer
	            && (!_turnFinished || _targetCells.isEmpty());
	}
}

