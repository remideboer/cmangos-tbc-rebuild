/**
 * What the world database says, in the words of the game. This package and {@code persist} are the only places that may
 * know SQL: {@code persist} for what the game writes, this package for what it only reads. The records here do not
 * follow the layout of a table, so another schema changes the readers and nothing else.
 * docs/adr/0003-sql-behind-a-data-layer.md
 */
package org.tbc.world.gamedata;
