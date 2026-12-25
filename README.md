# MAD: Logistics 0.1.84 • First public beta

Minecraft 1.21.1 • NeoForge • Java 21

Build a warehouse and put couriers to work. They collect requests from Village Mailboxes, check warehouse stock first and can collect surplus from other workers. Watch the request board as couriers combine stops and carry supplies back to the workers who need them. Automatic orders adjust when needs change. Your handwritten requests stay put.

Automatic deliveries require at least half a stack of the chosen item, even for a small shortage. Couriers can combine warehouse stock with surplus from up to four workers in one delivery. For example, 20 wheat seeds from storage and 12 from a farmer make one batch of 32. Couriers wait if stock or inbox space is insufficient. Tools travel individually and handwritten orders keep the quantity you choose.

Requires MAD: Core. Use 0.1.36 with this release on both client and server. MAD: Farming and MAD: Mining add worker requests. No Refined Storage network is needed.

## Your first delivery

1. Craft a Warehouse Controller with a Corner Foundation, a comparator and a hopper in any arrangement. Place the controller and three more Corner Foundations at the corners of a 5×5 square.
2. Sneak and right-click the controller with an empty hand. Position the preview and press Enter. Supply 48 logs, 96 planks, 64 cobblestone, 16 glass, 8 iron ingots and 12 wool in the construction kit.
3. Put a redstone block under the finished controller. Place double chests facing the rack aisles. Check the courier station for a backpack.
4. Place a Village Mailbox in a powered worker’s Home zone with room in front. Stock the warehouse with something the worker needs. During work hours, watch for the blue pickup flame and check the request board.

To dismantle, unload cargo, remove player storage and follow the controller prompts. Sneak and right-click twice. The controller, three Corner Foundations and deposited materials return to you. Overflow drops nearby.

## Development

Build MAD-Core first. Run `gradlew.bat clean build` with JDK 21. The build includes `checkHall`. See [HANDOFF.md](HANDOFF.md) for pending verification.
