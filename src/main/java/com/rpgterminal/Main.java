
// IMPORTS
package com.rpgterminal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Random;
import java.util.Scanner;
import java.util.Set;
import java.util.regex.Pattern;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        new TerminalGame().run();
    }
}

final class TerminalGame {
    private final Scanner scanner = new Scanner(System.in); // Scanner object to read user input from the terminal
    private final Renderer renderer = new Renderer(); // Renderer object to handle the drawing of the game state to the terminal

    void run() { // Title screen and main game loop

        // Show the title screen first
        titleScreen();


        while (true) {
            // Ask the user if they want to start a new game or quit
            System.out.print(Ansi.color(" Begin a new game? [enter] yes, q quit > ", Ansi.FG_FADED));
            String line = readLine();

            if (line.equalsIgnoreCase("q") || line.equalsIgnoreCase("quit")) { // If the user types "q" or "quit"
                renderer.clear();
                System.out.println(Ansi.color("See you next time.", Ansi.FG_FADED));
                return; // Quit the game
            }

            // Create a new game state object with a random seed
            GameState state = GameState.newGame(new Random());

            // Render the initial game state to terminal
            renderer.render(state);
        
            // Start the game loop
            playGame(state);

            // After the game ends, ask the user if they want to play again or quit
            System.out.print(Ansi.color("\n Play again? [enter] yes, q quit > ", Ansi.FG_FADED));
            String again = readLine();

            // If the user types "q" or "quit"
            if (again.equalsIgnoreCase("q") || again.equalsIgnoreCase("quit")) {
                renderer.clear();
                System.out.println(Ansi.color("Your lantern gutters out. Thanks for playing.", Ansi.FG_FADED));
                return; // Quit the game
            }
        }
    }

    private void playGame(GameState state) {
        // Main game loop that continues until the game is finished
        while (!state.isFinished()) {
            // Prompt the user for a command and read their input
            System.out.print(Ansi.color("\n Command (? help) > ", Ansi.FG_AMBER));
            String input = readLine().trim().toLowerCase();
            if (input.isEmpty()) { // If the user just presses enter without a command, re-render the game state and try again
                renderer.render(state);
                continue;
            }

            // Call the helper method handleCommand to process the user input and update the game state
            // This method returns a boolean showing wether the command consumed a turn or not
            // if it did, we call state.advanceMobs() to let the mobs take their actions, and then re-render the game state
            boolean consumedTurn = handleCommand(state, input);
            if (consumedTurn && !state.isFinished()) {
                state.advanceMobs();
            }
            renderer.render(state);
        }

        // After the game loop ends, check if the player won, quit, or died, and render the appropriate end screen
        if (state.victory) {
            renderer.renderVictory(state); // Victory screen if the player won
        } else if (state.quit) {
            renderer.clear(); // Clear the screen and show a result message if the player quit
            System.out.println(Ansi.color("You left with " + state.player.gold + " gold.", Ansi.FG_FADED));
        } else {
            renderer.renderDeath(state); // Death screen if the palyer died
        }
    }

    private boolean handleCommand(GameState state, String input) {
        // Movement commands: w/a/s/d or up/left/down/right or north/west/south/east
        // All move the player in the corresponding direction
        // If there is a mob thats in the tile they are trying to move into, they will attack it instead of moving
        if (input.equals("w") || input.equals("up") || input.equals("north")) {
            return state.tryMove(0, -1);
        } else if (input.equals("a") || input.equals("left") || input.equals("west")) {
            return state.tryMove(-1, 0);
        } else if (input.equals("s") || input.equals("down") || input.equals("south")) {
            return state.tryMove(0, 1);
        } else if (input.equals("d") || input.equals("right") || input.equals("east")) {
            return state.tryMove(1, 0);

        // Wait a turn command
        } else if (input.equals(".") || input.equals("wait") || input.equals("rest")) {
            return state.waitTurn();

        // Pickup loot command: g, get, or loot
        } else if (input.equals("g") || input.equals("get") || input.equals("loot")) {
            return state.pickUp();

        // Descend stairs command
        } else if (input.equals(">") || input.equals("descend")) {
            return state.descend();

        // Open inventory command: i, inv, or inventory
        } else if (input.equals("i") || input.equals("inv") || input.equals("inventory")) {
            return openInventory(state);

        // Help command: ?, help, or h
        } else if (input.equals("?") || input.equals("help") || input.equals("h")) {
            renderer.renderHelp();
            waitForEnter();
            return false;

        // Quit command: q, quit, or exit
        } else if (input.equals("q") || input.equals("quit") || input.equals("exit")) {
            state.quit = true;
            state.gameOver = true;
            return false;

        // If the user input does not match any of the commands listed above,
        // we print a message to the log section of the side panel saying
        // "Unknown command: [input]" and return false to indicate that no turn was consumed
        } else {
            state.log.add("Unknown command: " + input);
            return false;
        }
    }

    // This method handles the inventory screen, where a player can see their current items
    // and choose to use, equip, or drop them. 
    // It takes the current game state as a parameter 
    // and returns a boolean indicating wether the player used a turn in the inventory or not
    private boolean openInventory(GameState state) {

        while (true) {
            renderer.renderInventory(state); // Render the inventory screen with the current game state

            // Prompt the user for an inventory action and read their input
            System.out.print(Ansi.color("\n Inventory action > ", Ansi.FG_AMBER));
            String input = readLine().trim().toLowerCase(); // Cleanse the input by trimming whitespace and converting to lowercase

            // If the user input is empty or they type "x", "back", or "esc",
            // exit the inventory screen adn return false because no turn was used
            if (input.isEmpty() || input.equals("x") || input.equals("back") || input.equals("esc")) { 
                return false;
            }

            // If the user types "?" or "help", print a message to the log section of the side panel
            // With instructions on how to use the inventory, and then continue the loop to re-render the inventory screen
            // and wait for next user input
            if (input.equals("?") || input.equals("help")) {
                state.log.add("Inventory: number uses or equips, d<number> drops.");
                continue;
            }

            // Handle the drop item command which starts with "d" follwed by the inventory slot number
            // and drops the corresponding item from the invtentory onto the ground at the players current tile
            if (input.startsWith("d")) {

                int slot = parseSlot(input.substring(1)); // Call helper function parseSlot to get the inventory slot number form user input

                if (slot < 0) { // If the slot number is not valid, print a message to log and continue loop to wait for next user input
                    state.log.add("Drop which slot? Example: d2.");
                    continue;
                }
                // If the slot number is valid, call the drop method on the game state with the slot number to drop the item,
                // and if it returns true, we return true to indicate that a turn was used, otherwise we continue the loop
                if (state.drop(slot)) {
                    return true;
                }
                continue;
            }

            // Handle the use/equip item command which is just the inventory slot number
            int slot = parseSlot(input);
            if (slot < 0) { // If the slot numeber is not valid, print a message to log and continue loop to wait for next user input
                state.log.add("Choose a slot number, d<number>, or x.");
                continue;
            }
            // If the slot number is valid, call the useOrEquip method on the game state with the slot number
            // If it returns true, we return true to indicate that a turn was used, otherwise we continue the loop
            if (state.useOrEquip(slot)) {
                return true;
            }
        }
    }

    // Parse the user-inputted inventory slot number
    // Used to equip/use/drop items from the inventory screen
    private int parseSlot(String raw) {
        String text = raw.trim(); // Removes whitespace and converts to int

        // Check every character is a digit so we know it is a valid integer
        boolean isNumber = text.length() > 0;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) { // Catch the exception if the input is not a valid integer
                isNumber = false;
            }
        }

        if (isNumber) {
            int slot = Integer.parseInt(text) - 1;
            return slot; // Returns the slot number as an Optional which means it may or may not contain an integer
        } else {
            return -1; // Return empty if parsing fails
        }
    }

    // Print everything on the title screen
    // so that the user knows how to play the game before starting.
    private void titleScreen() {
        renderer.clear(); // Clear current screen
        System.out.println(Ansi.color("  T Y R O N E S   A D V E N T U R E S", Ansi.FG_BLOOD, Ansi.BOLD)); // Title
        System.out.println();

        System.out.println(Ansi.color("  A turn-based roguelike made by Lysandre for CSA", Ansi.FG_FADED)); // Credits
        System.out.println();

        System.out.println(Ansi.color("  Commands:", Ansi.FG_BONE, Ansi.BOLD)); // Keybinds list
        System.out.println(Ansi.color("    w/a/s/d move or attack      g pick up/open chest      i inventory", Ansi.FG_FADED));
        System.out.println(Ansi.color("    > descend stairs            . wait                    ? help", Ansi.FG_FADED));
        System.out.println();
    }

    // Helper method to read a line of user input from the terminal using the Scanner object
    private String readLine() {
        if (!scanner.hasNextLine()) { // If there is no next line to read, we return "q" to signal that the user wants to quit
            return "q";
        }
        return scanner.nextLine(); // Otherwise, we read and return the next line of input from the user
    }

    // Helper method to print a message prompting the user to press enter to continue, and then waits for the user to press enter
    private void waitForEnter() {
        System.out.print(Ansi.color("\n Press enter to return > ", Ansi.FG_FADED));
        readLine();
    }
}
// The GameState class represents the current state of the game:
// - player's stats and inventory
// - the layout of the dungeon
// - the mobs and items on the current floor
// - the player's visibility and what they have seen
// - the game log and turn count
// - whether the game is over, if the player won, or if they quit
// And methods to update the game state based on players actions and mob behavior
// Also includes helper methods for combat, mob movement, and line of sight calculations
final class GameState {
    // Constants for the width and height and depth of the map, used for generating the dungeon and controlling the difficulty
    static final int MAP_WIDTH = 62; 
    static final int MAP_HEIGHT = 24;
    static final int MAX_DEPTH = 5;

    final Random rng; // Random number generator used for all random things in the game
    final GameLog log = new GameLog(7); // Game log object that stores the most recent messages to be displayed in the side panel
    final Player player; // The player object that stores the players information

    Dungeon dungeon; // The current dungeon floor layout, including the rooms, corridors, and stairs

    List<Mob> mobs = new ArrayList<>(); // List of mobs currently on the floor, with their posisiton, hp, and other stats
    Map<Position, List<Item>> groundLoot = new HashMap<>(); // A map of positions on the floor and list of items that are on the ground at those positions
    Set<Position> chests = new HashSet<>(); // A set of positions on the floor where their are chests

    // 2D boolean arrays representing which tiles have been seen by the player and which tiles are invisible to the player 
    boolean[][] visible = new boolean[MAP_HEIGHT][MAP_WIDTH];
    boolean[][] seen = new boolean[MAP_HEIGHT][MAP_WIDTH];

    // Game state variables
    int depth = 1;
    int turn = 1;

    // Booleans for whether the game is over, if the player won, or if they quit.
    boolean gameOver;
    boolean victory;
    boolean quit;

    // Constructor for the GameState class, which takes a Random object as a parameter and initializes the player and random number generator
    private GameState(Random rng) {
        this.rng = rng;
        this.player = Player.startingHero(); // Initialize the player with the starting hero stats and inventory
    }

    // Static method to create a new game state with:
    // - a generated dungeon
    // - some starting items in the player's inventory
    // - an introductory message in the game log
    static GameState newGame(Random rng) {
        GameState state = new GameState(rng);

        state.generateDepth(1); // Generate the first floor of the dungeon

        state.player.inventory.add(Item.potion("Cow blood", Rarity.COMMON, 13, "Healthy but tastes bad.")); // Add a starting potion to the player's inventory
        state.player.inventory.add(Item.scroll("Abracadabra", Rarity.UNCOMMON, 7, "Burns visible enemies.")); // Add a starting scroll to the player's inventory

        // Intro story line added to console log
        state.log.add("You wake up without Latifa in your bed.");
        state.log.add("Find the tiara at level " + MAX_DEPTH + " to win her love back.");

        // Update the player's visibility based on their starting position
        state.updateVisibility();
        return state;
    }

    // Method to check if the game is finished, which is true if the game is over, if the player won, if the player quit, or if the player's hp is 0 or below
    boolean isFinished() {
        return gameOver || victory || quit || player.hp <= 0;
    }

    // Method to attempt to move the player in a given direction (dx, dy)
    boolean tryMove(int dx, int dy) {
        // Create a position object for the tile the player is trying to move into by translating their current position to passed coordinates
        Position next = player.pos.translate(dx, dy);

        // Check if the next position is out of bounds or not walkable,
        // and if so, print a message to the log and return false to indicate that the move was not successful
        if (!dungeon.inBounds(next) || !dungeon.isWalkable(next)) {
            log.add("Tyrone cannot walk here.");
            return false;
        }

        // Check if there is a mob at the next position,
        // and if so, attack the mob instead of moving, then call tick() to advance the turn and return true to indicate a move was made
        Mob target = mobAt(next); // Check if there is a mob at the next position by calling the mobAt helper method
        if (target != null) { // If there is a mob at the next position
            playerAttack(target); // Call the playerAttack helper method to attack the mob
            tick(); // Advance the turn by calling the tick() method
            return true; // Return true to indicate that a turn was used for the attack
        }

        // If there is no mob and the next position is walkable, 
        // - move the player to the next position
        // - update their visibility
        // - call tick() to advance the turn
        // - return true to indicate a move was made
        player.pos = next;
        updateVisibility();
        tick();
        return true;
    }

    // Method to wait a turn, which has a 20% chance to heal the player for 1hp, and then advnaces the turn
    boolean waitTurn() {
        int heal = 0;
        if (player.hp < player.maxHp) { // Only attempt to heal the player if its health is below the maximum health
            if (rng.nextInt(100) < 20) { // Generate a random number from 0-100, if its below 20, heal the player for 1hp
                heal = 1;
            }
        }

        // Increase the player hp by the heal amount, but not above their max hp
        player.hp = Math.min(player.maxHp, player.hp + heal);

        if (heal > 0) { // If the player was healed, print a messsage to log
            log.add("Tyrone feels better after that rest, +1hp.");
        } else { // If the player was not healed, print a different message to log
            log.add("Tyrone was not feeling better after that rest.");
        }

        // Advances the turn and return true to indicate a turn was used
        tick();
        return true;
    }

    // Helper method to handle picking up items from the ground or opening chests
    // If the player is on an item, they will pick it up and add it to their inventory
    // if they are on a chest, random loot will be generated and added to the ground at that posisition
    boolean pickUp() {
        // Boolean varaible to track whether the player picked up something or opened a chest
        boolean didSomething = false;

        // Store player's current position
        Position here = player.pos;

        // Check if there is a chest at the player's current position by checking
        // if the chests set contains the player's current position, and if so,
        // we remove the chest from the set and generate random loot
        if (chests.remove(here)) {
            // Initialize a list to hold the contents of the chest
            List<Item> contents = new ArrayList<>();

            int rolls = 1 + rng.nextInt(depth >= 4 ? 3 : 2); // Determine the number of rolls for loot generation

            // Roll for 1-3 items to be in the chest, with the number of rolls increasing at deeper levels
            for (int i = 0; i < rolls; i++) {
                contents.add(LootTable.randomItem(rng, depth + 1));
            } 

            // Generate a random amount of gold to be in the chest based on the current depth
            int gold = Dice.range(rng, 8 + depth * 3, 22 + depth * 8);

            contents.add(Item.gold(gold)); // Add the generated gold to the chest

            // If there is no existing loot at the player's current position
            if (!groundLoot.containsKey(here)) {
                groundLoot.put(here, new ArrayList<>()); // Initialize an empty list for loot at this position in the groundLoot map if it doesn't already exist
            }

            // Add the contents of the chest to the ground 
            List<Item> lootAtThisLocation = groundLoot.get(here);
            lootAtThisLocation.addAll(contents);

            // Print a message to log and set didSomething to true to indicate that the player opened a chest
            log.add("Tyrone has opened a magical chest.");
            didSomething = true;
        }

        // Check if there are any items on the ground at the player's current position to see if there is anything to pick upm, 
        List<Item> items = groundLoot.get(here);
        if (items == null || items.isEmpty()) {
            if (!didSomething) { // If the player did not open a chest, and there are no items to pick up, print a message to the log saying that there is nothing to pick up
                log.add("Tyrone tried to take air.");
                return false;
            }
            // If the player did open a chest but there are no items to pick up, we still want to advance the turn so the user can see the message about the chest and move on
            tick();
            return true;
        }

        // If there are items to pick up, we loop through them and attempt to add them to the players inventory,
        // if the item is gold, we add it directly to the player's gold and print a message to the log
        // If the item is not gold, we attempt to add it to the player's inventory, and if successful, we print a message to the log,
        // otherwise, if the player's inventory is full, we add the item to a list of remaining items that stay on the ground
        List<Item> remaining = new ArrayList<>();
        for (Item item : items) { // Loop through each item on the ground at the player's location
            // If the item is gold, add it to the player's gold
            if (item.kind == ItemKind.GOLD) {
                player.gold += item.value;
                log.add("Tyrone gathers " + item.value + " gold.");
                didSomething = true;
            // If the item is not gold, attempt to add it to the players inventory
            } else if (player.inventory.add(item)) {
                log.add("Tyrone takes " + item.coloredName() + ".");
                didSomething = true;
            // If the players inventory is full, add the item to a list of remaining items on the floor
            } else {
                remaining.add(item);
                log.add("Your pack is full. " + item.name + " stays on the floor.");
            }
        }

        // After attempting to pick up all the items, we update the groundLoot map to either
        // - remove the entry for the player's current position if there are no remaining items
        // - update the entry with the remaining items that were not picked up if there are some
        if (remaining.isEmpty()) {
            groundLoot.remove(here);
        } else {
            groundLoot.put(here, remaining);
        }

        // If the player either picked up an item or opened a chest, we advance the turn and return true to indicate a turn was used
        if (didSomething) {
            tick();
            return true;
        }
        return false;
    }

    // Helper method to handle descending the stairs into a new floor of the dungeon
    boolean descend() {
        // Check if the player is currently on the stairs by comparing their position to the stairs position
        if (!Objects.equals(player.pos, dungeon.stairs)) {
            log.add("No stairs descend here.");
            return false;
        }

        // If the player is on the stairs, we check if they have reached the maximum depth, and if so, we set victory and gameOver to true
        if (depth >= MAX_DEPTH) {
            victory = true;
            gameOver = true;
            log.add("Tyrone has reached the bottom of the dungeon, he reuinites with latifa.");
            return true;
        }

        // If the player is not at maximum depth:
        // - increment the depth
        // - generate a new floor of the dungeon with the generateDepth helper method
        // - heal the player for a small amount, print a message to the log about descending the stairs
        // - update the player's visibility 
        // - advance the turn
        // - return true to indicate that a turn was used
        depth++;
        generateDepth(depth);
        player.hp = Math.min(player.maxHp, player.hp + 5 + depth);
        log.add("Tyrone descended to depth " + depth + ". Good Luck.");
        updateVisibility();
        tick();
        return true;
    }

    // Helper method to handle dropping an item from the player's inventory at their current position
    boolean drop(int inventorySlot) {
        // If the inventory slot number provided is not valid, print a message in log and return false
        if (!player.inventory.validSlot(inventorySlot)) {
            log.add("No item sits in that slot.");
            return false;
        }

        // If the inventory slot number is valid,
        // remove the item from the players inventory and add it to the groundLoot map at the players current position
        Item item = player.inventory.remove(inventorySlot);
        // Make sure there is a list of items for this tile, then add the dropped item to it
        if (!groundLoot.containsKey(player.pos)) {
            groundLoot.put(player.pos, new ArrayList<>());
        }
        groundLoot.get(player.pos).add(item);

        log.add("You drop " + item.coloredName() + "."); // Print a message to log

        // Advance the turn and return true to indicate that a turn was used
        tick();
        return true;
    }

    // Helper method to handle using or equipping an item from the players inventory based on the item type and the inventory number argument
    boolean useOrEquip(int inventorySlot) {
        // If the inventory slot number is not valid, print a message and return false
        if (!player.inventory.validSlot(inventorySlot)) {
            log.add("Tryone tried to use air.");
            return false;
        }

        // If the inventory slot number is valid, get the item from the players inventory and check its type,
        // then handle using or equipping the item
        Item item = player.inventory.get(inventorySlot);

        if (item.kind == ItemKind.POTION) { // If its a consumable potion
            player.inventory.remove(inventorySlot); // Remove it from the inventory (consume)

            // Store players current hp for calculating the new hp after drinking
            int before = player.hp;

            // Heal the player for the amount specified by the potion, but cap it at the players max hp
            player.hp = Math.min(player.maxHp, player.hp + item.heal); // Take whichever is smaller: the max hp or the players health after drinking the potion

            log.add("Tyrone drank " + item.coloredName() + " and recovered " + (player.hp - before) + " health.");

            // Advance the turn and return true to indicate that a turn was used
            tick();
            return true;

        } else if (item.kind == ItemKind.SCROLL) { // If its a consumable scroll
            player.inventory.remove(inventorySlot); // Remove it from the inventory (consume)

            // For "the scroll of cinders", loop through all the mobs on the floor and damage it if its visible to the player
            int burned = 0;

            for (Mob mob : mobs) { // Loop through all mobs
                if (mob.alive && isVisible(mob.pos)) { // If the mob is alive and visible to the player
                    // Damage the mob for the specified scroll amount
                    mob.hp -= item.power;

                    // Increment the burned counter to keep track of how many mobs were damaged
                    burned++;

                    // If the mob's hp is now 0 or below
                    if (mob.hp <= 0) {
                        killMob(mob, true); // Kill the mob and grant xp to the player by calling the killMob helper method
                    }
                }
            }

            // If no mobs were burned
            if (burned == 0) {
                log.add("Tyrone used a scroll, but no mobs were in sight.");
            } else { // If mobs were burned
                // Determine if its "mob" or "mobs"
                String mobString;
                if (burned == 1) {
                    mobString = "mob";
                } else {
                    mobString = "mobs";
                }
                log.add("Tyrone burned " + burned + " " + mobString + ".");
            }

            // Remove any mobs that were killed by the scroll from the mobs list
            for (int i = mobs.size() - 1; i >= 0; i--) {
                Mob mob = mobs.get(i);

                if (!mob.alive) {
                    mobs.remove(i);
                }
            }

            // Advance the turn and return true to indicate that a turn was used
            tick();
            return true;

        } else if (item.kind == ItemKind.WEAPON) { // If its a weapon
            // Remove the weapon from the players inventory
            player.inventory.remove(inventorySlot);

            // Hold the players current weapon in a temporary variable
            Item old = player.weapon;

            // Swap the old weapon with the new one
            player.weapon = item;

            // If the player had an old weapon equipped, add it back to their inventory
            if (old != null) {
                player.inventory.add(old);
            }

            log.add("Tyrone equips " + item.coloredName() + ".");

            // Advance the turn and return true to indicate that a turn was used
            tick();
            return true;

        } else if (item.kind == ItemKind.ARMOR) { // If its armor
            // Remove the armor from the players inventory
            player.inventory.remove(inventorySlot);

            // Store the players current armor in a temporary variable
            Item old = player.armorItem;

            // Swap the old armor with the new one
            player.armorItem = item;

            // If the player had old armor equipped, add it back to their inventory
            if (old != null) {
                player.inventory.add(old);
            }

            log.add("Tyrone puts on a " + item.coloredName() + ".");

            // Advance the turn and return true to indicate that a turn was used
            tick();
            return true;

        } else if (item.kind == ItemKind.TREASURE || item.kind == ItemKind.GOLD) { // If the item is treasure or gold
            log.add("Tyrone tries to equip something that cannot be equipped.");
            return false;
        }
        // Return false to be safe
        return false;
    }

    // Helper method to handle advacing the mobs on the floor after the player takes an action that consumes a turn
    // For each mob, if the mob is alive and the player is alive, we check if the mob is adjacent to the player,
    // and if so, the mob attacks the player.
    // Otherwise, if the mob is within its vision range of the player, it will take a step towards the player
    // only if that next step is valid
    void advanceMobs() {
        // Order the mobs by distance to the player so that closer mobs move first,
        // and filter out any mobs that are not alive
        List<Mob> ordered = new ArrayList<>();
        for (Mob mob : mobs) {
            if (mob.alive) {
                ordered.add(mob);
            }
        }

        // Selection sort: repeatedly find the closest remaining mob and move it to the front
        for (int i = 0; i < ordered.size(); i++) {
            int closest = i;
            for (int j = i + 1; j < ordered.size(); j++) {
                if (ordered.get(j).pos.distance(player.pos) < ordered.get(closest).pos.distance(player.pos)) {
                    closest = j;
                }
            }
            // Swap the closest mob into position i
            Mob temp = ordered.get(i);
            ordered.set(i, ordered.get(closest));
            ordered.set(closest, temp);
        }

        // Loop through the ordered mobs
        for (Mob mob : ordered) {
            // If the mob is not alive or the player is not alive, skip to the next mob
            if (!mob.alive || player.hp <= 0) {
                continue;
            }

            // If the mob is adjacent the player
            if (mob.pos.chebyshev(player.pos) <= 1) {
                mobAttack(mob); // Helper method to handle the mob attacking the player
                continue; // Move on the the next mob after attacking
            }

            // If the mob is not adjacent
            int dist = mob.pos.distance(player.pos);
            if (dist <= mob.template.vision) { // If the player is within the mobs vision range
                // Get the next step towards the player by calling the nextStepToward helper method
                Position step = nextStepToward(mob.pos, player.pos, mob);
                // If the next step is 
                // - not null
                // - not the same as the mobs current position
                // - does not have another mob on it
                if (step != null && !Objects.equals(step, player.pos) && mobAt(step) == null) {
                    mob.pos = step; // Move the mob to the next step
                }
            }
        }

        // If the players hp is 0 or below after the mobs have attacked, set gameOver to true
        if (player.hp <= 0) {
            gameOver = true;
            log.add("Tyrone has been stabbed to death. He failed latifa.");
        }
        // Update the visibility for the next turn
        updateVisibility();
    }

    // Helper method to determine if a mob is in a specified position
    Mob mobAt(Position pos) {
        // Loop through all mobs
        for (Mob mob : mobs) {
            // If the mob is alive and the mobs position equals the passed position
            if (mob.alive && Objects.equals(mob.pos, pos)) {
                // Return the mob found
                return mob;
            }
        }
        // Otherwise, return null to indicate no mob was found in that position
        return null;
    }

    // Helper method to determine if the passed position is visible to the player
    boolean isVisible(Position pos) {
        // Check if the position is in bounds of the dungeon
        // and if the position is visible to the player by getting the 2D boolean array and checking for the pos coordinates
        return dungeon.inBounds(pos) && visible[pos.y()][pos.x()];
    }

    // Helper method to handle the player attacking a mob
    // It calculates:
    // - damage delt on mob based on attack power
    // - a random dice roll for a chance to crit
    // Then substracts mobs health by the attack power, calls the killMob helper method, and moves the player onto the mobs old position
    private void playerAttack(Mob mob) {
        // Calculates the base attack power + random number from 0-3
        int roll = player.attackPower() + Dice.range(rng, 0, 3);

        // Generates a number from 0-100, and if the number lands in the players critChance, add 4 attack power
        boolean crit = rng.nextInt(100) < player.critChance();
        if (crit) {
            roll += 4 + player.level;
        }

        // Calculate the ifnal damage by substracting the mobs armor from the roll, with a min of 1 damage for edge cases
        int damage = Math.max(1, roll - mob.template.armor);

        // Minus the mob health by the final damage
        mob.hp -= damage;

        // Print a different message for a crit vs a normal hit
        if (crit) {
            log.add("Tyrone lands a critical strike. " + mob.template.name + " was hurt by " + damage + ".");
        } else {
            log.add("Tyrone hit " + mob.template.name + " for " + damage + ".");
        }

        // If the mobs hp is 0 or below
        if (mob.hp <= 0) {
            killMob(mob, true); // Kill the mob with Xp
            player.pos = mob.pos; // Move the player onto the mobs tile
            updateVisibility(); // Update the players visibility since they moved
        }
    }

    // Helper method to handle killing a mob, it:
    // - Sets the mob to dead
    // - Prints a message to the log
    // - Grants Xp (if boolean is true)
    // - Drops gold and possibly loot on the ground
    private void killMob(Mob mob, boolean grantXp) {
        // If the mob is dead, do nothing and return
        if (!mob.alive) {
            return;
        }

        // Set the mob to dead and print a message
        mob.alive = false;
        log.add(mob.template.name + " died.");

        // If grantXp is tue, add the mobs xp value to the players xp and check for a level up
        if (grantXp) {
            player.xp += mob.template.xp;
            checkLevelUp();
        }

        // Roll for a random amount of gold to drop based on the mobs gold range
        int gold = Dice.range(rng, mob.template.goldMin, mob.template.goldMax);

        // If the gold amount is greater than 0
        if (gold > 0) {
            // Make sure there is a list of items for the tile
            if (!groundLoot.containsKey(mob.pos)) {
                groundLoot.put(mob.pos, new ArrayList<>()); // If there is no list, create one for that tile
            }
    
            groundLoot.get(mob.pos).add(Item.gold(gold)); // Add the gold to the tile
        }

        // Calculate the chance of dropping a random item based on the depth and the mobs drop bonus
        int dropChance = 24 + depth * 8 + mob.template.dropBonus;

        if (rng.nextInt(100) < dropChance) { // Roll for the item drop
            // Check if there is an item list at the tile
            if (!groundLoot.containsKey(mob.pos)) {
                groundLoot.put(mob.pos, new ArrayList<>()); // If there isnt, create oen
            }
            groundLoot.get(mob.pos).add(LootTable.randomItem(rng, depth)); // Add the random item to the tile
        }
    }

    // Helper method to handle a mob attacking the player
    // Calculates the damage delt based on:
    // - The mobs attack power
    // - a random dice roll
    // Substracts the damage from the players hp and print a message
    private void mobAttack(Mob mob) {
        // Calculate the base attack as the mobs attack power + a random number from 0 to the mobs variance
        int roll = mob.template.attack + Dice.range(rng, 0, mob.template.variance);

        // Calculate the damage by substracting the players armor from the roll, with a min of 1 damage
        int damage = Math.max(1, roll - player.armor());

        // Subtract the damage from the players hp, with a min of 0
        player.hp = Math.max(0, player.hp - damage);
    }

    // Simple helper method to go through and check if the player has leveled up
    // and if they have, then:
    // - Subtract the players xp needed for the next level up from the players xp
    // - Increment the level var
    // - Increase the players max hp by 6
    // - Fully heal the player to their new max hp
    // - Increase the players base attack by 1
    private void checkLevelUp() {
        while (player.xp >= player.nextLevelXp()) {
            player.xp -= player.nextLevelXp();
            player.level++;
            player.maxHp += 6;
            player.hp = player.maxHp;
            player.baseAttack++;
            log.add("Level up. Your resolve hardens to level " + player.level + ".");
        }
    }

    // Increase the turn counter.
    private void tick() {
        turn++;
    }

    // Helper method to generate a new floor of the dungeon at the passed depth
    // Resets all the floors state and placces new mobs and loot
    private void generateDepth(int newDepth) {
        // Generate a new dungeon layout with the static vars
        this.dungeon = Dungeon.generate(rng, MAP_WIDTH, MAP_HEIGHT);

        // Reset the mobs, ground loot, an chests for the new floor
        this.mobs = new ArrayList<>();
        this.groundLoot = new HashMap<>();
        this.chests = new HashSet<>();

        // Reset the visibility and seen arrays, to reset the players visibility.
        this.visible = new boolean[MAP_HEIGHT][MAP_WIDTH];
        this.seen = new boolean[MAP_HEIGHT][MAP_WIDTH];

        // Place the player at the center of the first room in the dungeon
        player.pos = dungeon.rooms.get(0).center();

        // Place mobs and loot on the floor
        placeMobs(newDepth);
        placeLoot(newDepth);
    }

    // Helper method to place mobs on the floor, it:
    // - Picks a random room (other than the first)
    // - spawns mobs
    private void placeMobs(int newDepth) {
        List<Room> rooms = dungeon.rooms;

        // Finds the target number of mobs to spawn based on the depth, capped by the # of availible rooms - the first
        int target = Math.min(rooms.size() - 1, 5 + newDepth * 2);

        // Loop the target # until we spawned all of the mobs
        for (int i = 0; i < target; i++) {
            // Pick a random room that is not the first room 
            Room room = rooms.get(1 + rng.nextInt(rooms.size() - 1));

            // Pick a random floor tile within the room to spawn the mob
            Position pos = room.randomFloor(rng);

            // If the chosen position is the players position or already has a mob, skip and try again
            if (Objects.equals(pos, player.pos) || mobAt(pos) != null) {
                continue;
            }

            // Spawns a random mob template appropriate for the depth at the chosen location
            mobs.add(Mob.spawn(MobTemplate.pickRandomMobT(rng, newDepth), pos));
        }
    }

    // Helper method to place loot piles and chests on the floor
    // They both spawn in random rooms, except for chests which cannot spawn in the starting room
    private void placeLoot(int newDepth) {
        // Determine the number of loot piles to place based on the depth
        int piles = 5 + newDepth;

        // Loop until we have placed the target number of loot piles
        for (int i = 0; i < piles; i++) {
            // Pick a random room from the dungeon
            Room room = dungeon.rooms.get(rng.nextInt(dungeon.rooms.size()));

            // Pick a rnadom floor tile within the room to place the loot on
            Position pos = room.randomFloor(rng);

            // Place the loot if the position is not the players starting position
            if (!Objects.equals(pos, player.pos)) {
                // make sure there is a list of items for this pile
                if (!groundLoot.containsKey(pos)) {
                    groundLoot.put(pos, new ArrayList<>()); // If not, make one.
                }

                // Add the random ground loot to the tile
                groundLoot.get(pos).add(LootTable.randomItem(rng, newDepth));
            }
        }

        // Same thing but for chests
        int chestCount = Math.min(5, 2 + newDepth);
        for (int i = 0; i < chestCount; i++) {
            Room room = dungeon.rooms.get(1 + rng.nextInt(dungeon.rooms.size() - 1));
            Position pos = room.randomFloor(rng);
            if (!Objects.equals(pos, player.pos) && mobAt(pos) == null) {
                chests.add(pos);
            }
        }
    }

    // Helper method to find the next step towards a position using Bread-First Search (BFS) pathfinding
    // Basically, we start at the start pos and find the next nearby tiles, then for every tile we loop:
    // - Find the nearby tiles, and add them to a queue
    // - if the tile is the goal, find the path (stored in the parent map) and then pass the first step.
    // Returns the next position the mob should move to, or null if there is none
    private Position nextStepToward(Position start, Position goal, Mob self) {
        // Creates a deque which is a double-ended queue so we can access elemtns from both ways
        Queue<Position> queue = new ArrayDeque<>();

        // Map of each position to the position it came to preserve paths
        Map<Position, Position> parent = new HashMap<>();

        // Add the start position to the queue and mark it as its own parent
        queue.add(start);
        parent.put(start, start);

        // Loop through all positions in the queue until it finds teh goal or runs out of posibilities
        while (!queue.isEmpty()) {
            // Remove the next position from the queue
            Position current = queue.remove();

            // If we have reached the goal tile, break out of the loop
            if (Objects.equals(current, goal)) {
                break;
            }

            // Loop through each neighboring tile
            for (Position next : current.Neighbors()) {
                // Skip the neighboring tiles that are out of bounds, not walkable, or already visited
                if (!dungeon.inBounds(next) || !dungeon.isWalkable(next) || parent.containsKey(next)) {
                    continue;
                }

                // Skip neighbors that have another mob on them, unless self is a mob
                Mob occupant = mobAt(next);
                if (occupant != null && occupant != self) {
                    continue;
                }

                // Mark the neighbor as visited by recording the current position as its parent
                parent.put(next, current);

                // Add the neighbor to the queue to be processed next
                queue.add(next);
            }
        }

        // if the goal tile has not been reached, return null
        if (!parent.containsKey(goal)) {
            return null;
        }

        // Now we have to reconstruct the path by walking back from the goal to the start using the parent map (similar to a backward pass in an AI model)
        // The next step we return is the first position after the start position on the path
        Position step = goal;
        while (!Objects.equals(parent.get(step), start)) {
            step = parent.get(step);
        }
        return step;
    }

    // Helper method to update the players visibility based on their current position and sight radius
    // Marks all tiles within the sight radius as visible and seen
    void updateVisibility() {
        // Reset the visibility array by marking all tiles as not visible (2D pass)
        for (int y = 0; y < dungeon.height; y++) {
            for (int x = 0; x < dungeon.width; x++) {
                visible[y][x] = false;
            }
        }

        // Get the players sight radius
        int radius = player.sightRadius();

        // Loop through every tile within a square area around the player
        for (int y = player.pos.y() - radius; y <= player.pos.y() + radius; y++) {
            for (int x = player.pos.x() - radius; x <= player.pos.x() + radius; x++) {
                Position pos = new Position(x, y);

                // Skip tiles that are out of bounds or outside the actual circular sight radius
                if (!dungeon.inBounds(pos) || player.pos.distance(pos) > radius) {
                    continue;
                }

                // If the tile has line of sight to the player, mark it seen and visible
                if (hasLineOfSight(player.pos, pos)) {
                    visible[y][x] = true;
                    seen[y][x] = true;
                }
            }
        }
    }

    // Helper method to determine if there is a clear line of sight between two positions
    // Bresenhams line algorithm is used to step from one position to another

    // Its actually kind of simple, we are just creating a straight line between one point and another,
    // then going along checking the tiles closest to the line (using the error var)
    // and if a tile is blocking vision, we return false, otherwise there is a clear line of sight, so we return true.

    // Checks if any tiles along the way blocks vision
    private boolean hasLineOfSight(Position from, Position to) {
        // Get the starting and ending coordinates
        int x0 = from.x();
        int y0 = from.y();
        int x1 = to.x();
        int y1 = to.y();

        // Calculates the abolsute difference in x and y between the two positions
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);

        // Determine the step direction for x and y (+1 or -1)
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;

        // Initialize the error term for Bresenhams algorithm
        int err = dx - dy;

        // Loop forever (break when reached the target or hit a blocking tile)
        while (true) {
            // If we reached the target position, then there is a clear line of sight so we return true
            if (x0 == x1 && y0 == y1) {
                return true;
            }

            // If we are not at the starting position and the current tile blocks vision, return false
            if (!(x0 == from.x() && y0 == from.y()) && dungeon.blocksVision(new Position(x0, y0))) {
                return false;
            }

            // Step to the next positin based off of the error term
            int err2 = err * 2;
            if (err2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (err2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }
}

// The renderer class handles drawing the game state to the terminal
// like the map, side panel, inventory, help screen, and end screen
// This is just as important as the GameState class, because
// without this class we would have a functioning game "API" with no way to display it
final class Renderer {
    // Regex pattern is used to strip ANSI color codes from strings to measure visible text length
    private static final Pattern ANSI_PATTERN = Pattern.compile("\033\\[[;\\d]*m");

    // The width of the inventory screen box in characters
    private static final int INVENTORY_WIDTH = 78;

    // Helper method to clear the terminal using ANSI escape codes
    void clear() {
        System.out.print("\033[H\033[2J"); // Moves the cursor to the top-left and clears the screen
        System.out.flush(); // Flushes the output to make sure the clear command is sent immediately
    }

    // Main render method that draws the entire game state to the terminal incl.:
    // - The title bar
    // - the dungeon map
    // - The side panel with player stats, gear, commaands, signs, and log
    void render(GameState state) {
        // Update the players visibility 
        state.updateVisibility();

        // Clear the terminal screen before drawing a new frame
        clear();

        // Print the title bar at the top of the screen
        System.out.println(Ansi.color(" TYRONES FANTABULOUS ADVENTURES", Ansi.FG_BLOOD, Ansi.BOLD));
        System.out.println(Ansi.color(" " + "-".repeat(GameState.MAP_WIDTH + 41), Ansi.FG_EDGE));

        // Build the side panel as a list of strings where one string is one line
        List<String> side = sidePanel(state);

        // Loop through each row of the dungeon and print the map line followed
        // by the corresponding side panel line
        for (int y = 0; y < state.dungeon.height; y++) {
            String mapLine = renderMapLine(state, y); // Build this map line for this row
            String sideLine = y < side.size() ? side.get(y) : ""; // Get the side panel line for this row, or an empty string
            System.out.println(" " + mapLine + "  " + sideLine);
        }

        // Print the bottom border of the screen
        System.out.println(Ansi.color(" " + "-".repeat(GameState.MAP_WIDTH + 41), Ansi.FG_EDGE));
    }

    // Method to render the inventory sreen, which shows the players equipped gear, gold, and inventory
    void renderInventory(GameState state) {

        // Clear the screen first
        clear();
        Player player = state.player;

        // Print the inventory header
        System.out.println(Ansi.color(" INVENTORY", Ansi.FG_AMBER, Ansi.BOLD));
        System.out.println();

        // print the equpped gear box
        System.out.println(boxTop("EQUIPPED"));
        System.out.println(equippedRow("Weapon", player.weapon, "+" + player.weapon.attack + " attack"));
        System.out.println(equippedRow("Armor", player.armorItem, "+" + player.armorItem.defense + " armor"));

        // Print the purse line with the players gold and combat stats
        System.out.println(boxLine(" "
                + Ansi.color("Purse", Ansi.FG_FADED)
                + "   " + Ansi.color(player.gold + " gold", Ansi.FG_CHEST, Ansi.BOLD)
                + "      " + Ansi.color("Total attack " + player.attackPower() + "   Total armor " + player.armor(), Ansi.FG_BONE)));
        System.out.println(boxLine(" " + Ansi.color("Equipped gear is active. Pack slots below are carried items.", Ansi.FG_FADED)));
        System.out.println(boxBottom());
        System.out.println();

        // Print the pack box with the current number of items and capacity
        System.out.println(boxTop("PACK " + player.inventory.items.size() + "/" + player.inventory.capacity));

        // If the pack is empty, print a message
        if (player.inventory.items.isEmpty()) {
            System.out.println(boxLine(" " + Ansi.color("Your pack is empty.", Ansi.FG_FADED)));
        } else {
            // Otherwise, print the pack contents grouped by category
            System.out.println(inventoryHeader());
            boolean wroteAny = false;
            // Use a bitwise OR operator (the |=) to simply make wroteAny the output of renderInventoryGroup
            wroteAny |= renderInventoryGroup(player, "CONSUMABLES", ItemKind.POTION, ItemKind.SCROLL);
            wroteAny |= renderInventoryGroup(player, "GEAR IN PACK", ItemKind.WEAPON, ItemKind.ARMOR);
            wroteAny |= renderInventoryGroup(player, "VALUABLES", ItemKind.TREASURE, ItemKind.GOLD);
            
            // If no items were written, print a fallback message
            if (!wroteAny) {
                System.out.println(boxLine(" " + Ansi.color("No carried items.", Ansi.FG_FADED)));
            }
        }
        System.out.println(boxBottom());

        // Print the inventory action hints at the bottom of the screen
        System.out.println();
        System.out.println(Ansi.color(" Use: number = drink/read/equip    d<number> = drop    x = return", Ansi.FG_FADED));
        System.out.println(Ansi.color(" " + "-".repeat(INVENTORY_WIDTH), Ansi.FG_EDGE));

        // Print the most recent log messages at the bottom of the inventory screen
        renderRecentLog(state);
    }

    // Helper method to build a single row of the equipped gear sectio
    // Shows the slot label, the item name, the effect, and a description
    private String equippedRow(String label, Item item, String effect) {
        String content = " "
                + padAnsi(Ansi.color(label, Ansi.FG_FADED), 8)
                + padAnsi(inventoryName(item, 26), 28)
                + padAnsi(Ansi.color(effect, Ansi.FG_BONE), 16)
                + Ansi.color(truncatePlain(item.description, 23), Ansi.FG_FADED);
        return boxLine(content);
    }

    // Helper method to render a group of inventory items of a given category
    // Returns true if any items were rendered
    private boolean renderInventoryGroup(Player player, String title, ItemKind kindA, ItemKind kindB) {
        // Builds a list of inventory slots that contain items of the given kinds
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < player.inventory.items.size(); i++) {
            ItemKind kind = player.inventory.items.get(i).kind;
            if (kind == kindA || kind == kindB) {
                slots.add(i);
            }
        }

        // If no items were found for the given group, return false
        if (slots.isEmpty()) {
            return false;
        }

        // Print the group header and then each item row with its description
        System.out.println(boxSubheader(title));
        for (int slot : slots) {
            Item item = player.inventory.items.get(slot);
            System.out.println(inventoryRow(slot, item));
            System.out.println(inventoryDescription(item));
        }

        // Return true because it rendered atleast one item
        return true;
    }

    // Helper method to build the column header row for the inventory pack section
    private String inventoryHeader() {
        String content = " "
                + padAnsi(Ansi.color("#", Ansi.FG_FADED), 4)
                + padAnsi(Ansi.color("Item", Ansi.FG_FADED), 28)
                + padAnsi(Ansi.color("Type", Ansi.FG_FADED), 12)
                + padAnsi(Ansi.color("Effect", Ansi.FG_FADED), 17)
                + Ansi.color("Action", Ansi.FG_FADED);
        return boxLine(content);
    }

    // Helper method to build a single inventory item row showing slot number, name, type, effect, and action
    private String inventoryRow(int slot, Item item) {
        String content = " "
                + padAnsi(Ansi.color(String.valueOf(slot + 1), Ansi.FG_AMBER, Ansi.BOLD), 4)
                + padAnsi(inventoryName(item, 26), 28)
                + padAnsi(Ansi.color(item.kind.label, Ansi.FG_FADED), 12)
                + padAnsi(Ansi.color(effectText(item), Ansi.FG_BONE), 17)
                + Ansi.color(actionText(item), actionColor(item));
        return boxLine(content);
    }

    // Helper method to build a description line for an inventory item (indented and truncated)
    private String inventoryDescription(Item item) {
        return boxLine(" " + Ansi.color("    " + truncatePlain(item.description, 70), Ansi.FG_FADED));
    }

    // Helper method to format an items name with its rarity color and bold styling, truncated to fit a given width
    private String inventoryName(Item item, int width) {
        return Ansi.color(truncatePlain(item.name, width), item.rarity.color, Ansi.BOLD);
    }

    // Helper method to build the effect text for an item based on its kind
    // (e.g. "+X attack" for weapons, "heal X HP" for potions, etc.)
    private String effectText(Item item) {
        if (item.kind == ItemKind.WEAPON) {
            return "+" + item.attack + " attack";
        } else if (item.kind == ItemKind.ARMOR) {
            return "+" + item.defense + " armor";
        } else if (item.kind == ItemKind.POTION) {
            return "heal " + item.heal + " HP";
        } else if (item.kind == ItemKind.SCROLL) {
            return item.power + " all seen";
        } else if (item.kind == ItemKind.TREASURE) {
            return "worth " + item.value;
        } else {
            return item.value + " gold";
        }
    }

    // Helper method to build the action text for an item based on its kind
    // (e.g. "equip" for weapons and armor, "drink" for potions, etc.)
    private String actionText(Item item) {
        if (item.kind == ItemKind.WEAPON || item.kind == ItemKind.ARMOR) {
            return "equip";
        } else if (item.kind == ItemKind.POTION) {
            return "drink";
        } else if (item.kind == ItemKind.SCROLL) {
            return "read";
        } else if (item.kind == ItemKind.TREASURE) {
            return "keep";
        } else {
            return "collect";
        }
    }

    // Helper method to get the color for the action text based on the item kind
    // Equip actions are amber, consumable actions are uncommon green, and other actions are chest gold
    private String actionColor(Item item) {
        if (item.kind == ItemKind.WEAPON || item.kind == ItemKind.ARMOR) {
            return Ansi.FG_AMBER;
        } else if (item.kind == ItemKind.POTION || item.kind == ItemKind.SCROLL) {
            return Ansi.FG_UNCOMMON;
        } else {
            return Ansi.FG_CHEST;
        }
    }

    // Helper method to build the top border of a box with a title (e.g. "+-- EQUIPPED ----+")
    private String boxTop(String title) {
        String label = "-- " + title + " ";
        int right = Math.max(0, INVENTORY_WIDTH - label.length());
        return Ansi.color(" +" + label + "-".repeat(right) + "+", Ansi.FG_EDGE);
    }

    // Helper method to build a subheader row inside a box (e.g. "| -- CONSUMABLES ----|")
    private String boxSubheader(String title) {
        String label = " -- " + title + " ";
        int right = Math.max(0, INVENTORY_WIDTH - label.length());
        return Ansi.color("|" + label + "-".repeat(right) + "|", Ansi.FG_EDGE);
    }

    // Helper method to build a content line inside a box (with vertical bars on each side)
    private String boxLine(String content) {
        return Ansi.color("|", Ansi.FG_EDGE) + padAnsi(content, INVENTORY_WIDTH) + Ansi.color("|", Ansi.FG_EDGE);
    }

    // Helper method to build the bottom border of a box (e.g. "+----------+")
    private String boxBottom() {
        return Ansi.color(" +" + "-".repeat(INVENTORY_WIDTH) + "+", Ansi.FG_EDGE);
    }

    // Method to render the help screen which shows the player how to play the game
    void renderHelp() {
        clear();
        System.out.println(Ansi.color(" HELP", Ansi.FG_AMBER, Ansi.BOLD));
        System.out.println(Ansi.color(" " + "-".repeat(76), Ansi.FG_EDGE));
        System.out.println(Ansi.color(" Movement", Ansi.FG_BONE, Ansi.BOLD));
        System.out.println(Ansi.color("   w/a/s/d move one tile. Moving into a mob attacks it.", Ansi.FG_FADED));
        System.out.println(Ansi.color("   . waits a turn. Waiting can restore a small amount of health.", Ansi.FG_FADED));
        System.out.println();
        System.out.println(Ansi.color(" Loot", Ansi.FG_BONE, Ansi.BOLD));
        System.out.println(Ansi.color("   g picks up loot and opens chests on your tile.", Ansi.FG_FADED));
        System.out.println(Ansi.color("   ! marks loot. & marks a chest. > marks stairs to the next depth.", Ansi.FG_FADED));
        System.out.println();
        System.out.println(Ansi.color(" Inventory", Ansi.FG_BONE, Ansi.BOLD));
        System.out.println(Ansi.color("   i opens the pack. Enter a number to drink, read, or equip.", Ansi.FG_FADED));
        System.out.println(Ansi.color("   d<number> drops an item onto the floor.", Ansi.FG_FADED));
        System.out.println();
        System.out.println(Ansi.color(" Goal", Ansi.FG_BONE, Ansi.BOLD));
        System.out.println(Ansi.color("   Descend to depth " + GameState.MAX_DEPTH + " and claim the Latifa's tiara.", Ansi.FG_FADED));
        System.out.println(Ansi.color(" " + "-".repeat(76), Ansi.FG_EDGE));
    }

    // Method to render the victory screen when the player has won the game
    void renderVictory(GameState state) {
        clear();
        System.out.println(Ansi.color(" TYRONE CLAIMED THE TIARA", Ansi.FG_AMBER, Ansi.BOLD));
        System.out.println(Ansi.color(" Latifa is free, and the tiara is yours.", Ansi.FG_BONE));
        System.out.println();
        System.out.println(Ansi.color(" Depth reached: " + state.depth, Ansi.FG_FADED));
        System.out.println(Ansi.color(" Level: " + state.player.level, Ansi.FG_FADED));
        System.out.println(Ansi.color(" Gold: " + state.player.gold, Ansi.FG_FADED));
    }

    // Method to render the death screen when the player has died
    void renderDeath(GameState state) {
        clear();
        System.out.println(Ansi.color(" TYRONE DIED", Ansi.FG_BLOOD, Ansi.BOLD));
        System.out.println(Ansi.color(" You will never see latifa again.", Ansi.FG_FADED));
        System.out.println();
        System.out.println(Ansi.color(" Depth reached: " + state.depth, Ansi.FG_FADED));
        System.out.println(Ansi.color(" Turn: " + state.turn, Ansi.FG_FADED));
        System.out.println(Ansi.color(" Gold: " + state.player.gold, Ansi.FG_FADED));
        System.out.println();
        renderRecentLog(state);
    }

    // Helper method to build a single row of the dungeon map by concatenating the rendered cells for each column
    private String renderMapLine(GameState state, int y) {
        String line = "";
        for (int x = 0; x < state.dungeon.width; x++) {
            Position pos = new Position(x, y);
            line += renderCell(state, pos);
        }
        return line;
    }

    // Helper method to render a single cell of the dungeon map based on the game state
    // The cell can be:
    // - blank if the tile has never been seen
    // - dimmed if the tile has been seen but is not currently visible
    // - the player, a mob, a chest, or loot if visible and present
    // - a wall, floor, or stairs tile otherwise
    private String renderCell(GameState state, Position pos) {
        if (!state.seen[pos.y()][pos.x()]) {
            return " ";
        }

        boolean visible = state.visible[pos.y()][pos.x()];
        if (!visible) {
            Tile tile = state.dungeon.tile(pos);
            if (tile.type == TileType.WALL) {
                return Ansi.color("#", Ansi.FG_EDGE);
            } else if (tile.type == TileType.FLOOR) {
                return Ansi.color(".", Ansi.FG_DIM);
            } else {
                return Ansi.color(">", Ansi.FG_EDGE);
            }
        }

        if (Objects.equals(state.player.pos, pos)) {
            return Ansi.color("@", Ansi.FG_AMBER, Ansi.BOLD);
        }

        Mob mob = state.mobAt(pos);
        if (mob != null) {
            return Ansi.color(String.valueOf(mob.template.glyph), mob.template.color, Ansi.BOLD);
        }

        if (state.chests.contains(pos)) {
            return Ansi.color("&", Ansi.FG_CHEST, Ansi.BOLD);
        }

        List<Item> items = state.groundLoot.get(pos);
        if (items != null && !items.isEmpty()) {
            return Ansi.color("!", items.get(0).rarity.color, Ansi.BOLD);
        }

        Tile tile = state.dungeon.tile(pos);
        if (tile.type == TileType.WALL) {
            return Ansi.color("#", Ansi.FG_WALL);
        } else if (tile.type == TileType.FLOOR) {
            return Ansi.color(".", Ansi.FG_FLOOR);
        } else {
            return Ansi.color(">", Ansi.FG_STAIRS, Ansi.BOLD);
        }
    }

    // Helper method to build the side panel as a list of strings (one string per line)
    // The side panel shows the players stats, gear, commands, signs legend, and recent log messages
    private List<String> sidePanel(GameState state) {
        Player p = state.player;
        List<String> lines = new ArrayList<>();
        lines.add(Ansi.color("+-- DELVER ----------------------------+", Ansi.FG_EDGE));
        lines.add(panel("Depth", state.depth + " / " + GameState.MAX_DEPTH, Ansi.FG_AMBER));
        lines.add(panel("Turn", String.valueOf(state.turn), Ansi.FG_FADED));
        lines.add(panel("HP", bar(p.hp, p.maxHp, 18, Ansi.FG_BLOOD) + " " + p.hp + "/" + p.maxHp, Ansi.FG_BONE));
        lines.add(panel("Level", p.level + "  XP " + p.xp + "/" + p.nextLevelXp(), Ansi.FG_BONE));
        lines.add(panel("Attack", String.valueOf(p.attackPower()), Ansi.FG_BONE));
        lines.add(panel("Armor", String.valueOf(p.armor()), Ansi.FG_BONE));
        lines.add(panel("Gold", String.valueOf(p.gold), Ansi.FG_CHEST));
        lines.add(Ansi.color("+-- GEAR ------------------------------+", Ansi.FG_EDGE));
        lines.add(panel("Weapon", truncateAnsi(p.weapon.coloredName(), 24), Ansi.FG_BONE));
        lines.add(panel("Armor", truncateAnsi(p.armorItem.coloredName(), 24), Ansi.FG_BONE));
        lines.add(Ansi.color("+-- COMMANDS --------------------------+", Ansi.FG_EDGE));
        lines.add(Ansi.color("| w/a/s/d move  g loot/open  i pack   |", Ansi.FG_FADED));
        lines.add(Ansi.color("| > descend     . wait       ? help   |", Ansi.FG_FADED));
        lines.add(Ansi.color("+-- SIGNS -----------------------------+", Ansi.FG_EDGE));
        lines.add(Ansi.color("| @ you  ! loot  & chest  > stairs    |", Ansi.FG_FADED));
        lines.add(Ansi.color("| letters are mobs; colors are danger |", Ansi.FG_FADED));
        lines.add(Ansi.color("+-- LOG -------------------------------+", Ansi.FG_EDGE));
        for (String message : state.log.recent()) {
            lines.add(logLine(message));
        }
        return lines;
    }

    // Helper method to print the most recent log messages to the screen (used by the inventory and death screens)
    private void renderRecentLog(GameState state) {
        for (String message : state.log.recent()) {
            System.out.println(" " + Ansi.color(message, Ansi.FG_FADED));
        }
    }

    // Helper method to build a single panel row in the side panel (a label and a value padded to fit)
    private String panel(String label, String value, String color) {
        String raw = label + ": " + stripAnsi(value);
        int maxValue = Math.max(0, 35 - label.length() - 2);
        String displayed = truncateAnsi(value, maxValue);
        String content = Ansi.color(label + ":", Ansi.FG_FADED) + " " + Ansi.color(displayed, color);
        return "|" + padAnsi(content, 37) + "|";
    }

    // Helper method to build a single log line in the side panel (truncated to fit)
    private String logLine(String message) {
        String trimmed = stripAnsi(message);
        if (trimmed.length() > 35) {
            trimmed = trimmed.substring(0, 32) + "...";
        }
        return "|" + padAnsi(Ansi.color(trimmed, Ansi.FG_FADED), 37) + "|";
    }

    // Helper method to build a horizontal bar (e.g. for HP) showing a filled portion and an empty portion
    private String bar(int current, int max, int width, String color) {
        int filled = Math.max(0, Math.min(width, (int) Math.round((current / (double) max) * width)));
        return Ansi.color("[" + "#".repeat(filled) + "-".repeat(width - filled) + "]", color);
    }

    // Helper method to pad a string with spaces on the right to reach a target visible width (ignoring ANSI codes)
    private String padAnsi(String text, int width) {
        int length = stripAnsi(text).length();
        if (length >= width) {
            return text;
        }
        return text + " ".repeat(width - length);
    }

    // Helper method to truncate a string to a target visible width (ignoring ANSI codes), adding an ellipsis if needed
    private String truncateAnsi(String text, int width) {
        String stripped = stripAnsi(text);
        if (stripped.length() <= width) {
            return text;
        }
        return stripped.substring(0, Math.max(0, width - 3)) + "...";
    }

    // Helper method to truncate a plain (no ANSI) string to a target width, adding an ellipsis if needed
    private String truncatePlain(String text, int width) {
        if (text.length() <= width) {
            return text;
        }
        return text.substring(0, Math.max(0, width - 3)) + "...";
    }

    // Helper method to strip all ANSI escape codes from a string using the precompiled regex pattern
    private String stripAnsi(String text) {
        return ANSI_PATTERN.matcher(text).replaceAll("");
    }
}

// The dungeon class represents a single floor of the dungeon, like:
// - The width and height of the map
// - A 2D array of tiles to represent the map
// - The position of the stairs
// Has helper methods to generate a new dungeon and check tile properties
final class Dungeon {
    final int width; // Width of the map in tiles
    final int height; // Height of the map in tiles
    final Tile[][] tiles; // 2D array of tiles to represent the map
    final List<Room> rooms; // List of rooms
    Position stairs; // Pos of stairs

    // Contructor for the Dungeon class that just initializes the instance variables with the arguments
    private Dungeon(int width, int height, Tile[][] tiles, List<Room> rooms) {
        this.width = width;
        this.height = height;
        this.tiles = tiles;
        this.rooms = rooms;
    }

    // Method to generate a new dungeon with the given width and height using random rooms and corridors
    // Tries up to 50 times to generate a dungeon with at least 8 rooms, and throws an exception if it cant
    static Dungeon generate(Random rng, int width, int height) {
        // Try 50 times to generate a good dungeon
        for (int attempt = 0; attempt < 50; attempt++) {

            // Init a 2D array of tiles
            Tile[][] tiles = new Tile[height][width];

            // Make every single one a wall for now
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    tiles[y][x] = new Tile(TileType.WALL);
                }
            }

            // Init an empty list of rooms
            List<Room> rooms = new ArrayList<>();

            // Try to place up to 90 random rooms in the dungeon
            for (int i = 0; i < 90; i++) {
                // Pick a random position for the rooms within the map bounds
                int roomWidth = Dice.range(rng, 5, 11);
                int roomHeight = Dice.range(rng, 4, 8);
                int x = Dice.range(rng, 1, width - roomWidth - 2);
                int y = Dice.range(rng, 1, height - roomHeight - 2);
                Room room = new Room(x, y, roomWidth, roomHeight);
                
                // Check if the new room crosses with any existing rooms
                boolean intersects = false;
                for (Room existing : rooms) {
                    if (existing.intersects(room)) {
                        intersects = true;
                    }
                }

                if (intersects) { // If it intersects, skip this room and try again
                    continue;
                }

                // Carve out the room by setting its tiles to floor
                carveRoom(tiles, room);

                // If the room is not the first room, connect it to the previous room with a corridor
                if (!rooms.isEmpty()) {
                    connect(tiles, rooms.get(rooms.size() - 1).center(), room.center(), rng);
                }

                // Add the room to the list of rooms
                rooms.add(room);
            }

            // If there are atleast 8 rooms, create the dungeon and place the stairs in the last room
            if (rooms.size() >= 8) {
                Dungeon dungeon = new Dungeon(width, height, tiles, rooms);
                dungeon.stairs = rooms.get(rooms.size() - 1).center(); // get the last room
                dungeon.tiles[dungeon.stairs.y()][dungeon.stairs.x()] = new Tile(TileType.STAIRS); // Make a random tile in the last room type stair
                return dungeon;
            }
        }
        // After 50 tries of generating a valid dungeon, give up
        throw new IllegalStateException("Could not generate dungeon");
    }

    // Helper method to check if a position is within the boudns of the dungeon
    boolean inBounds(Position pos) {
        return pos.x() >= 0 && pos.y() >= 0 && pos.x() < width && pos.y() < height;
    }

    // Helper method to check if a position is walkable
    boolean isWalkable(Position pos) {
        TileType type = tile(pos).type;
        return type == TileType.FLOOR || type == TileType.STAIRS;
    }

    // Helper method to check if a position blocks vision (if its a wall)
    boolean blocksVision(Position pos) {
        return tile(pos).type == TileType.WALL;
    }

    // Helper method to get the tile at a given position
    Tile tile(Position pos) {
        return tiles[pos.y()][pos.x()];
    }

    // Static helper method to carve out a room by setting all tiles within the room bounds to floor
    private static void carveRoom(Tile[][] tiles, Room room) {
        for (int y = room.y(); y < room.y() + room.height(); y++) { // go through the y bounds
            for (int x = room.x(); x < room.x() + room.width(); x++) { // go through the x bounds
                tiles[y][x] = new Tile(TileType.FLOOR); // Make every tile within type floor
            }
        }
    }

    // Static helper method that connects to positions with an L-shaped corridor
    // It randomly chooses whether to carve horizontally then vertically, or vertically then horizontally
    private static void connect(Tile[][] tiles, Position from, Position to, Random rng) {
        if (rng.nextBoolean()) { // Carve horizontally then vertically
            carveHorizontal(tiles, from.x(), to.x(), from.y());
            carveVertical(tiles, from.y(), to.y(), to.x());
        } else { // Carve vertically then horizontally
            carveVertical(tiles, from.y(), to.y(), from.x());
            carveHorizontal(tiles, from.x(), to.x(), to.y());
        }
    }

    // Static helper method to carve a horizontal corridor
    // x1 & x2 are point-to-point where the corridor should be,
    // and int y is the row where it should be carved
    private static void carveHorizontal(Tile[][] tiles, int x1, int x2, int y) { 
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) { // loops through the smaller number to the larger number
            tiles[y][x] = new Tile(TileType.FLOOR); // Make floor
        }
    }

    // Static helper method to carve a vertical corridor
    private static void carveVertical(Tile[][] tiles, int y1, int y2, int x) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            tiles[y][x] = new Tile(TileType.FLOOR);
        }
    }
}

// The Room record represents a rectangular room in the dungeon that starts at its top-left corner (x,y) and dimensions
record Room(int x, int y, int width, int height) {
    // Returns the center position of the room
    Position center() {
        return new Position(x + width / 2, y + height / 2);
    }

    // Returns a random floor position within the room
    Position randomFloor(Random rng) {
        return new Position(Dice.range(rng, x + 1, x + width - 2), Dice.range(rng, y + 1, y + height - 2));
    }

    // Checks if this room intersects with another room with a 1-tile buffer around
    boolean intersects(Room other) {
        return x <= other.x + other.width + 1
                && x + width + 1 >= other.x
                && y <= other.y + other.height + 1
                && y + height + 1 >= other.y;
    }
}

// The position record represents a single tile position on the map by its x and y coords
record Position(int x, int y) {
    // Returns a new position offset by the given dx and dy values
    Position translate(int dx, int dy) {
        return new Position(x + dx, y + dy);
    }

    // Returns the distance between this position and another
    // This specific type of distance calculation is called manhattan distance
    int distance(Position other) {
        return Math.abs(x - other.x) + Math.abs(y - other.y);
    }

    // Returns the Chebyshev distance between this position and another position
    // Chebyshev just returns the max of the absolute distances
    // Used for checking adjacents including diagonals
    int chebyshev(Position other) {
        return Math.max(Math.abs(x - other.x), Math.abs(y - other.y));
    }

    // Returns a list of the four neighbors of a position
    List<Position> Neighbors() {
        return List.of(
                new Position(x + 1, y),
                new Position(x - 1, y),
                new Position(x, y + 1),
                new Position(x, y - 1)
        );
    }
}

// The tile class represents a single tile on the map with a type of:
// - Wall
// - Stair
// - Floor
final class Tile {
    final TileType type;

    // Constructor to create a tile with the given type
    Tile(TileType type) {
        this.type = type;
    }
}

// Enumerator representing the different kinds of tiles in the dungeon
// Why did I use an enum instead of a list or something?
// Simplicity. An enum has no "type", no item. Its just a static set of values
enum TileType {
    WALL,
    FLOOR,
    STAIRS
}

// The player class represents the player character with their:
// - Stats
// - Eqipped gear
// - inventory
final class Player {
    // Set the player with base values
    Position pos = new Position(0, 0);
    int hp = 32;
    int maxHp = 32;
    int baseAttack = 3;
    int level = 1;
    int xp = 0;
    int gold = 0;
    Item weapon;
    Item armorItem;
    Inventory inventory = new Inventory(14);

    // Static method to create a new starting player with a default weapon and armor
    static Player startingHero() {
        Player player = new Player();
        player.weapon = Item.weapon("Rusty Shank", Rarity.COMMON, 2, "Rusty blade found in back pocket.");
        player.armorItem = Item.armor("Mom's Knitted Sweater", Rarity.COMMON, 1, "Beuatiful but itchy.");
        return player;
    }

    // Returns the players total attack power that includes base attack + level bonus + weapon bonus
    int attackPower() {
        return baseAttack + level / 2 + weapon.attack;
    }

    // Return the players total armor value from their equipped armor
    int armor() {
        return armorItem.defense;
    }

    // Return the players critical hit chance percentage that scales with level but capped at 12
    int critChance() {
        return 9 + Math.min(12, level * 2);
    }

    // Returns the players sight radius (used for testing)
    int sightRadius() {
        return 8;
    }

    // Returns the amount of xp needed to reach the next level, its just the current level times 12 with a base of 18
    int nextLevelXp() {
        return 18 + level * 12;
    }
}


// The inventory class represents the players inventory with a fixed capacity of slots
// There are methods to add, get, remove, and validate items in the inventory
final class Inventory {
    final int capacity; // Max number of items in the inventory
    final List<Item> items = new ArrayList<>(); // List of items currently in the inventory


    // Contructor that creates an inventory with the capacity instance var
    Inventory(int capacity) {
        this.capacity = capacity;
    }

    // Method to add an item to the inventory, returns true based on execute status
    boolean add(Item item) {
        // If the inventory is full, return false
        if (items.size() >= capacity) {
            return false;
        }

        // Otherwise add the item and return true
        items.add(item);
        return true;
    }

    // Method to get the item at the given index in the inventory
    Item get(int index) {
        return items.get(index);
    }

    // Method to remove and return the item at the given index in the inventory
    Item remove(int index) {
        return items.remove(index);
    }

    // Method to check if the given index is a valid slot in the inventory
    // Check the bounds of the inventory (0-inventory size) and return true or false if within bounds
    boolean validSlot(int index) {
        return index >= 0 && index < items.size();
    }
}

// The mob class represents an enemy with:
// - Position
// - hp
// - Alive status
final class Mob {
    final MobTemplate template;
    Position pos;
    int hp;
    boolean alive = true;

    // Contructor to create a mob with the given template and position and at full hp
    private Mob(MobTemplate template, Position pos) {
        this.template = template;
        this.pos = pos;
        this.hp = template.maxHp;
    }

    // Static method to spawn a new mob with the given template at the given position 
    static Mob spawn(MobTemplate template, Position pos) {
        return new Mob(template, pos);
    }
}

// The MobTemplate class represents the stats and appearance of a type of mob
// There are currently 5 unique mobs that all have different stats
final class MobTemplate {
    static final List<MobTemplate> ALL = List.of(
            new MobTemplate("Linus", 'a', Ansi.FG_MOB_WEAK, 10, 3, 2, 0, 7, 8, 2, 6, 0, 1),
            new MobTemplate("Alcodray", 'b', Ansi.FG_MOB_BONE, 14, 4, 2, 1, 7, 11, 4, 10, 5, 1),
            new MobTemplate("Hopper", 'w', Ansi.FG_MOB_WISP, 12, 5, 3, 0, 9, 13, 5, 12, 10, 2),
            new MobTemplate("Frazier", 'h', Ansi.FG_MOB_HEX, 18, 6, 3, 1, 8, 17, 8, 18, 18, 3),
            new MobTemplate("Pitale", 'k', Ansi.FG_MOB_KNIGHT, 25, 7, 4, 3, 7, 25, 12, 28, 20, 4)
    );

    
    final String name; // Display name
    final char glyph; // Character to draw the mob
    final String color; // Color code to draw the mob
    final int maxHp; // The hp of the mob
    final int attack; // The base attack power of the mob
    final int variance; // The random bonus added to the mobs attack
    final int armor; // The armor value of the mob
    final int vision; // How far the mob can see and chase the player
    final int xp; // the amount of xp the player gets for killing the mob
    final int goldMin; // min amount of gold to drop when killed
    final int goldMax; // max amount of gold to drop when killed
    final int dropBonus; // A bonus to the chance of dropping an item when killed
    final int minimumDepth; // The min depth this mob can spawn (harder mobs spawn deeper)

    // Contructor to init all of the fields of the mob template
    private MobTemplate(String name, char glyph, String color, int maxHp, int attack, int variance, int armor,
                        int vision, int xp, int goldMin, int goldMax, int dropBonus, int minimumDepth) {
        this.name = name;
        this.glyph = glyph;
        this.color = color;
        this.maxHp = maxHp;
        this.attack = attack;
        this.variance = variance;
        this.armor = armor;
        this.vision = vision;
        this.xp = xp;
        this.goldMin = goldMin;
        this.goldMax = goldMax;
        this.dropBonus = dropBonus;
        this.minimumDepth = minimumDepth;
    }

    // Static method to pick a random mob template that is good for the passed dungeon depth
    // Only templates whos min depth is at or below the current depth are valid
    static MobTemplate pickRandomMobT(Random rng, int depth) {
        List<MobTemplate> pool = new ArrayList<>(); // Create a new list of valid mobs

        // Loop through all the mob templates
        for (MobTemplate template : ALL) {
            // If the mob min depth is at or below the current depth
            if (template.minimumDepth <= depth) {
                pool.add(template); // add to list of eligible mobs
            }
        }
        // Return a random mob template from the list of valid mobs
        return pool.get(rng.nextInt(pool.size()));
    }
}

// The item class represents an ite in the game
// All of the fields are final since items cannot be changed
final class Item {
    final String name; // The display name
    final ItemKind kind; // The kind
    final Rarity rarity; // The rarity 
    final int attack; // The attack bonus if its a weapon
    final int defense; // The defense bonus if its armor
    final int heal; // The healing amount if its a potion
    final int power; // The power if its a scroll
    final int value; // The gold value if its treasure
    final String description; // A short description

    // Constructor to init all of the fields of the item
    private Item(String name, ItemKind kind, Rarity rarity, int attack, int defense, int heal, int power, int value,
                 String description) {
        this.name = name;
        this.kind = kind;
        this.rarity = rarity;
        this.attack = attack;
        this.defense = defense;
        this.heal = heal;
        this.power = power;
        this.value = value;
        this.description = description;
    }

    // Static helper methods to create specific kinds of items with the passed arguments
    static Item weapon(String name, Rarity rarity, int attack, String description) {
        return new Item(name, ItemKind.WEAPON, rarity, attack, 0, 0, 0, 0, description);
    }
    static Item armor(String name, Rarity rarity, int defense, String description) {
        return new Item(name, ItemKind.ARMOR, rarity, 0, defense, 0, 0, 0, description);
    }
    static Item potion(String name, Rarity rarity, int heal, String description) {
        return new Item(name, ItemKind.POTION, rarity, 0, 0, heal, 0, 0, description);
    }
    static Item scroll(String name, Rarity rarity, int power, String description) {
        return new Item(name, ItemKind.SCROLL, rarity, 0, 0, 0, power, 0, description);
    }
    static Item treasure(String name, Rarity rarity, int value, String description) {
        return new Item(name, ItemKind.TREASURE, rarity, 0, 0, 0, 0, value, description);
    }
    static Item gold(int value) {
        return new Item("Gold", ItemKind.GOLD, Rarity.COMMON, 0, 0, 0, 0, value, "Loose coins.");
    }

    // Returns the items name colored by its rarity 
    String coloredName() {
        // Special handling if its gold
        if (kind == ItemKind.GOLD) {
            return Ansi.color(value + " gold", Ansi.FG_CHEST, Ansi.BOLD);
        }
        // Otherwise return the name colored by rarity
        return Ansi.color(name, rarity.color, Ansi.BOLD);
    }
}

// Enumerator representing the different kinds of items
enum ItemKind {
    WEAPON("weapon"),
    ARMOR("armor"),
    POTION("potion"),
    SCROLL("scroll"),
    TREASURE("treasure"),
    GOLD("gold");

    final String label;

    ItemKind(String label) {
        this.label = label;
    }
}

// Enumerator representing the different rarities of items
// With different colors for each rarity
enum Rarity {
    COMMON("common", Ansi.FG_BONE),
    UNCOMMON("uncommon", Ansi.FG_UNCOMMON),
    RARE("rare", Ansi.FG_RARE),
    EPIC("epic", Ansi.FG_EPIC),
    RELIC("relic", Ansi.FG_RELIC);

    final String label;
    final String color;

    Rarity(String label, String color) {
        this.label = label;
        this.color = color;
    }
}

// The LootTable class contains all the possible item drops in the game organized by kind and rarity
// and provides a method to generate a random item appropriate for the current depth
final class LootTable {
    // List of weapon drops
    private static final List<Item> WEAPONS = List.of(
            Item.weapon("Trusty Sword", Rarity.COMMON, 3, "Looks pretty solid."),
            Item.weapon("Spiky Mace", Rarity.UNCOMMON, 4, "Heavy and pointy.."),
            Item.weapon("Succulent Saber", Rarity.RARE, 6, "Why is it succulent?"),
            Item.weapon("Diamond Axe", Rarity.EPIC, 8, "Crafted with real diamonds."),
            Item.weapon("Double Shank", Rarity.RELIC, 11, "Whats better than one shank?")
    );

    // List of armor drops
    private static final List<Item> ARMOR = List.of(
            Item.armor("Cow Dung", Rarity.COMMON, 2, "Stiffens into real armor."),
            Item.armor("Chainmail socks", Rarity.UNCOMMON, 3, "Feet-first protection."),
            Item.armor("Golden Vest", Rarity.RARE, 5, "2karat gold."),
            Item.armor("Obsidian Plates", Rarity.EPIC, 7, "Forged in ancient volcanoes."),
            Item.armor("Mech Suit", Rarity.RELIC, 9, "High-tech exoskeleton.")
    );

    // List of potion drops
    private static final List<Item> POTIONS = List.of(
            Item.potion("Cow blood", Rarity.COMMON, 13, "Healthy but tastes bad."),
            Item.potion("Filtered cow blood", Rarity.UNCOMMON, 20, "Healthy and tasty."),
            Item.potion("Enhanced cow blood", Rarity.RARE, 29, "Healthy, tasty, and powerful")
    );

    // List of scroll drops
    private static final List<Item> SCROLLS = List.of(
            Item.scroll("Abracadabra", Rarity.UNCOMMON, 7, "Burns visible enemies."),
            Item.scroll("Eurika", Rarity.RARE, 11, "Burns and poisons enemies."),
            Item.scroll("Siup", Rarity.EPIC, 16, "Burns, poisons, and insults enemies.")
    );

    // list of treasure drops
    private static final List<Item> TREASURES = List.of(
            Item.treasure("Silver Crown", Rarity.COMMON, 18, "The second-place prince's jewel."),
            Item.treasure("Gold Painting", Rarity.RARE, 95, "A valuable piece of art."),
            Item.treasure("Mona Lisa", Rarity.EPIC, 160, "Picasso's best work")
    );

    // Private constructor to preent something called instantation of the loot table since all of its methods are static
    private LootTable() {
    }

    // Helper method to generate a random item that is good for the given depth
    // Picks a random category and random item from that category
    // Sometimes converts treasure to gold
    static Item randomItem(Random rng, int depth) {
        // roll a random number from 0-99 to pick the item category
        int roll = rng.nextInt(100);

        Item item;
        if (roll < 30) { // 30% chance of a potion
            item = scaledChoice(rng, POTIONS, depth);
        } else if (roll < 48) { // 18% chance of a weapon
            item = scaledChoice(rng, WEAPONS, depth);
        } else if (roll < 66) { // 18% chance of armor
            item = scaledChoice(rng, ARMOR, depth);
        } else if (roll < 82) { // 16% chance of a scroll
            item = scaledChoice(rng, SCROLLS, depth);
        } else { // 18% chance of a treasure
            item = scaledChoice(rng, TREASURES, depth);
        }

        // If the item is a treasure, there is a 55% chance to conver it to gold
        if (item.kind == ItemKind.TREASURE && rng.nextInt(100) < 55) {
            return Item.gold(Dice.range(rng, 5 + depth * 4, 20 + depth * 9));
        }
        return item;
    }

    // Helper method to pcik a random item from a list with weighting towards items that are good for the current depth
    // Higher depths have a higher chance of picking rarer items
    private static Item scaledChoice(Random rng, List<Item> items, int depth) {
        // The max index we can pick is the smaller of the last index in the list or the current depth -1
        int maxIndex = Math.min(items.size() - 1, Math.max(0, depth - 1));
        int index;

        // There is a chance to pick the next rarer item beyond the normal max for this depth
        if (rng.nextInt(100) < 12 + depth * 6) {
            index = Math.min(items.size() - 1, maxIndex + 1);
        } else { // otherwise, pick a random item from the normal range
            index = rng.nextInt(maxIndex + 1);
        }
        return items.get(index);
    }
}

// The GameLog class is a fixed-size log of recent game messages
// Old log messages are removed when the log reaches capacity to make room for new ones
final class GameLog {
    private final int capacity; // The max number of messages the log can hold
    // A dequeue is used because we need to remove messages from the front and add messages to the back
    private final ArrayDeque<String> messages = new ArrayDeque<>();

    // Contructor to init the log with the given capacity
    GameLog(int capacity) {
        this.capacity = capacity;
    }

    // Helper method to add a new message to the log, removing the oldest message if the log is at cap
    void add(String message) {
        // If the log is at cap or beyond, remove the oldest message
        if (messages.size() >= capacity) {
            messages.removeFirst();
        }
        // Add the new message to the back of the log
        messages.addLast(message);
    }

    // Method to get a list of the recent messages in the log, in order from oldest to newst
    List<String> recent() {
        return new ArrayList<>(messages);
    }
}

// The Dice class is a utility class with a static helper method that rolls random numbers
final class Dice {
    // Private contructor to prevent instantiation
    private Dice() {
    }

    // Static mehtod to roll a random integer between minInclusive and maxExclusive
    // If max is less than or equal to min, just return min
    static int range(Random rng, int minInclusive, int maxInclusive) {
        if (maxInclusive <= minInclusive) {
            return minInclusive;
        }
        return minInclusive + rng.nextInt(maxInclusive - minInclusive + 1);
    }
}

// The Ansi class is a utility class that contains ANSI escape sequences to add colors and styles to text
// All fields and methods are static since this class is a utility class for color constants and helper methods
// AI was used to generate the color palette and escape codes.
final class Ansi {
    static final String RESET = "\033[0m";
    static final String BOLD = "\033[1m";
    static final String DIM = "\033[2m";

    static final String FG_BLOOD = "\033[38;5;131m";
    static final String FG_AMBER = "\033[38;5;179m";
    static final String FG_BONE = "\033[38;5;250m";
    static final String FG_FADED = "\033[38;5;244m";
    static final String FG_DIM = "\033[38;5;236m";
    static final String FG_EDGE = "\033[38;5;238m";
    static final String FG_WALL = "\033[38;5;240m";
    static final String FG_FLOOR = "\033[38;5;235m";
    static final String FG_STAIRS = "\033[38;5;214m";
    static final String FG_CHEST = "\033[38;5;178m";
    static final String FG_UNCOMMON = "\033[38;5;108m";
    static final String FG_RARE = "\033[38;5;111m";
    static final String FG_EPIC = "\033[38;5;141m";
    static final String FG_RELIC = "\033[38;5;220m";
    static final String FG_MOB_WEAK = "\033[38;5;144m";
    static final String FG_MOB_BONE = "\033[38;5;252m";
    static final String FG_MOB_WISP = "\033[38;5;117m";
    static final String FG_MOB_HEX = "\033[38;5;169m";
    static final String FG_MOB_KNIGHT = "\033[38;5;167m";
    static final String FG_MOB_SHADE = "\033[38;5;99m";

    private Ansi() {
    }

    /// Static helper method to wrap a string in a single ANSI color code and reset
    static String color(String text, String code) {
        return code + text + RESET;
    }

    // Static helper method overload to wrap astring in two ANSI color odes like a color and bold
    static String color(String text, String code1, String code2) {
        return code1 + code2 + text + RESET;
    }
}
