/**
 * What has to survive a restart: reading and writing characters, items, mail, pets and auctions.
 * {@link CharacterStore} is the door, {@link CharacterSaveWriter} writes off the world thread, and there is one class
 * for each table or group of tables. Nobody else writes SQL for characters.
 */
package org.tbc.world.persist;
