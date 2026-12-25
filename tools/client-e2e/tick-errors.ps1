# How often the world broke off a tick, by the lines of world.log. Enemies stand still meanwhile and spells come late (D-27).
function TickErrors([string[]] $log) { @($log | Where-Object { $_ -match 'ERROR \S*World - tick' }).Count }
