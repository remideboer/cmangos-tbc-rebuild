/**
 * What happens in the world, step by step. {@link World} ties the parts together and has the tick; around it is one
 * class for each thing that goes on: creatures that act, fights that start and end, blows that land, pets, flights,
 * dangers of the world. It uses {@code combat}, {@code spell} and {@code ai} for the rules, and {@link Broadcaster} to
 * show the result.
 */
package org.tbc.world.world;
