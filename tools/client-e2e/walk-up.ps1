# Steps that walk up to an enemy that wanders. The definition needs Watch.plates and a helper on F9 that selects the enemy.
# Without -Range the character stops at about 10 yards; with it, within the range of that action button.
# -Far: the nameplate of an enemy at 20 yards or more comes and goes, so every fourth key is a step forward.
param([Parameter(Mandatory)] [string] $Enemy, [int] $Range = 0, [int] $Full = 0, [switch] $Far, [switch] $Wide, [switch] $Star, [switch] $Turn, [switch] $Ahead, [switch] $Fine)
@{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $Enemy; full = $Full; seconds = 50; clear = 'F9'; setup = "no $Enemy" } }
# -Fine: smaller turns, for a client that draws slowly: a key is then held longer and the enemy passes the middle (round 34).
# -Turn: only turns to the enemy, within some 20 yards of it, for who casts or throws.
# A turns to the left until the enemy is in front.
# -Wide: the enemy may be 40 yards away, where it has no nameplate; the character walks a circle of some 25 yards.
# -Ahead: the enemy walks about 20 to 35 yards straight ahead; the character walks 8 yards, looks all around, and again.
# -Star: the enemy stands at 20 to 27 yards; the character steps out in every direction and comes back, so that others stay out of it.
@{ Keys = $(if ($Wide) { 'A:250', 'W:1400' } elseif ($Star) { 'A:250', 'W:1000', 'S:1500' } elseif ($Ahead) { @('W:400') * 3 + @('A:250') * 8 } else { 'A:250', 'A:250', 'W:400' }); Every = $(if ($Wide -or $Star) { 1600 } else { 800 }); Observe = @{ name = 'closer'; cond = 'view'; seconds = $(if ($Wide -or $Star -or $Ahead) { 75 } else { 40 }); setup = "$Enemy did not come into view" } }
# The last turn goes on after the picture. Without a rest the enemy passes the middle of the view and counts as in front.
@{ Keys = @(); Observe = @{ name = 'rest'; cond = 'wait'; wait = 1.5; seconds = 4 } }
@{ Keys = $(if ($Far) { 'A:70', 'A:70', 'A:70', 'W:300' } elseif ($Ahead) { , 'A:70' } elseif ($Fine) { , 'A:50' } else { , 'A:100' }); Every = $(if ($Ahead -or $Fine) { 700 } else { 900 }); After = 1800; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = $(if ($Far -or $Fine) { 70 } else { 40 }); setup = "could not turn to $Enemy" } }
if ($Turn) { return }
@{ Keys = @('W:250'); Every = 500; Observe = @{ name = 'near'; cond = 'near'; seconds = 40; setup = "could not walk up to $Enemy" } }
@{ Keys = @($(if ($Ahead) { 'A:70' } else { 'A:100' })); Every = $(if ($Ahead) { 700 } else { 900 }); After = 1800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 40; setup = "could not turn to $Enemy from nearby" } }
if ($Range) { @{ Keys = @('W:150'); Every = 500; Observe = @{ name = 'reach'; cond = 'reach'; range = $Range; seconds = 30; setup = "did not come within reach of $Enemy" } } }
