# Engineering Decision Records (EDR)

Process, test, and ratchet *cycle* decisions for the 8606 rebuild — how we
change code safely, not where a type lives (that is [ADR](../adr/)).

| ID | Title | Status |
|---|---|---|
| [EDR-0001](0001-characterization-then-extract.md) | Characterization then Fowler Extract Class; lower-only ratchets | Accepted |

## When to write an EDR

- Red-green / refactor cycle template changes
- Oracle rules (wire vs domain assert, characterization before move)
- Soft-cap / rebuild-loop process changes that agents must follow

Package ownership → ADR. Mechanical extracts that already follow EDR-0001 need
no new EDR.
