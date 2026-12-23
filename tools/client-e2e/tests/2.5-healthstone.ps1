# 2.5 (a) a Healthstone costs one Soul Shard. Once per start of the world: the stone stays in the bags.
@{
    Account = 'tester'; Character = 'Lifetap'; NeedsCommit = 'b3573361' # the Servant stays at 1 health and goes on fighting; it also holds 3e931184: a relog ends the old fight
    Seconds = 60
    Patience = 5 # an enemy may attack: no logout, the client is closed
    Helpers = @{}
    Watch = @{ items = @{ used = 6265; made = 22103 }; cast = $true }
    Steps = @(
        # DummySpells.java:52: 27230 makes item 22103, and refuses while there is one in the bags.
        @{ Keys = @(); Observe = @{ name = 'bags'; cond = 'bags'; none = 22103; item = 6265; atLeast = 1; seconds = 5
                setup = 'already has a Healthstone, or no Soul Shard; the test characters need a fresh start' } }
        @{ Keys = @('2'); Every = 5000; Observe = @{ name = 'stone'; cond = 'made'; item = 22103; seconds = 30 } }
        # The shard may leave the bags just after the stone arrives.
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 5 } }
    )
    NotProven = '(b) the 2 minute cooldown on the icon of the Healthstone: the stone is on no bar, and "bar" in content/testers takes spells only',
        'The shard count that the button shows; the bags are counted'
    Judge = {
        $items = @(Lines 'items')
        $stone = First @($items | Where-Object { $_.F.made -gt 0 })
        $used = (First $items).F.used; $left = (Last $items).F.used
        Check 'Create Healthstone gives a stone' $(if ($stone) { $true } elseif ($timeouts -contains 'stone') { $false }) $(if ($stone) { 'item 22103 in the bags' } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        Check 'Create Healthstone costs one shard' $(if ($stone) { $used - $left -eq 1 }) "$used -> $left"
    }
}
