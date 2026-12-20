# Home Lab & Projects

A working notebook for the small projects around the flat and the home lab: **what is done**, *what is blocked*, and the notes that go with each piece of work.

> [!abstract] Weekend focus
> Finish the bookshelf, tidy the network closet, and leave Sunday afternoon free for a bike ride.

## Bookshelf build

- [x] Measure the alcove
- [x] Buy the oak boards
- [/] Sand the edges
- [ ] Apply the first coat of oil
- [ ] Fit the brackets
- [ ] Mount the shelves and check with a level
- [!] Buy wall anchors before Saturday

### Cutting plan

| Part | Length | Width | Quantity |
| :--- | ---: | ---: | ---: |
| Side panel | 184 cm | 28 cm | 2 |
| Shelf | 76 cm | 26 cm | 4 |
| Back brace | 76 cm | 8 cm | 2 |

> [!warning]- Check the wall behind the plasterboard
> One stud is missing on the left side. Use two anchors there and test with the shelf empty before loading books.

```json
{
  "project": "bookshelf",
  "budget": 140,
  "currency": "USD",
  "materials": ["oak", "brackets", "oil"]
}
```

## Network closet

- [x] Label the patch cables
- [/] Mount the new switch on the shelf
- [ ] Move the NAS to the top shelf
- [ ] Add the cable guide under the desk
- [ ] Update the network diagram
- [?] Does the old UPS still hold a charge?

### Diagram notes

```text
internet -> router -> switch (8 port)
                        |-- desk
                        |-- tv
                        |-- nas
                        |-- access point
```

> [!tip] Label both ends
> Label each cable at both ends before moving anything. The next person who looks at this will thank you.

> > Nested quote for the utility box:
> > Keep the spare keystone jacks in the little yellow box.

## Desk and shelves

- [ ] Clear the desk drawer
- [x] Order the monitor arm
- [ ] Install the cable tray
- [ ] Sort the toolbox
  - [x] Screwdrivers
  - [ ] Drill bits
  - [ ] Spare fuses
- [ ] Donate the old printer

### Small script for the label printer

```python
labels = ["desk", "tv", "nas", "access-point"]

for index, name in enumerate(labels, start=1):
    print(f"PORT {index}: {name}")
```

### Shell tidy-up

```bash
#!/usr/bin/env bash
set -euo pipefail
mkdir -p ~/backups/labels
cp ~/labels/*.png ~/backups/labels/
```

### Unit test idea

```kotlin
fun cableLabel(port: Int, name: String): String =
    "PORT $port: $name"

fun main() {
    check(cableLabel(1, "desk") == "PORT 1: desk")
    println("labels ok")
}
```

An indented code block works too:

    git status
    git add labels/
    git commit -m "add network closet labels"

---

### Reading and references

- [ ] Read the chapter on shelf loads
- [ ] Save the [bracket guide](https://example.com/brackets)
- [ ] Try the <https://example.com/bookshelf-plan> calculator

> [!example] Photo idea
> - [ ] Shelf in progress
> - [ ] Finished corner with books
> - [ ] Network closet before and after

### Ideas for later

- [ ] Build a small pegboard for tools
- [ ] Add a shelf for the 3D printer
- [ ] Make a plywood cover for the recycling bins

> [!success]+ Finish checklist
> - [ ] Tools put away
> - [ ] Offcuts in the recycling
> - [ ] Work area swept
> - [ ] Tea break

## > Someday

- [ ] Build a standing desk
- [ ] Rewire the loft
- [ ] Print a holder for the soldering iron

### Calendar note

Add the measuring tape and spirit level to the weekend list:

- [ ] Blue tape measure
- [ ] Small spirit level
- [ ] Pencil and paper

Avoid rushing the last coat of oil: the finish needs **eight hours** between coats and the room needs ventilation.

- Open the window
- Keep the cat out of the room
- Leave a note for the evening

> [!caution] Ventilation
> Oil-soaked rags can heat up; let them dry flat outside before throwing them away.
