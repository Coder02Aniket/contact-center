# Design system — Contact Center Routing Platform

Status: design foundation for Phase 4 (frontend). No implementation yet.
Audience: whoever writes the CSS. Every value here is final unless this file changes.

Companion: [`PRODUCT.md`](./PRODUCT.md) — audiences, jobs, real vs assumed, non-goals.
Nothing in this document adds a feature. If a component is not described, it does not exist.

---

## 1. Art direction

**A dispatch board, not a dashboard: flat mineral-grey planes, rows locked to one grid,
a single jade signal colour, and elapsed time drawn as a thin horizontal bar instead of a
badge.**

The product's raw material is waiting — seconds accumulating against a queue. So time is
the one thing that is drawn: a 3 px bar that grows along the bottom edge of a row, a
countdown that shrinks, a right-aligned column of `mm:ss` that never moves between screens.
Everything else is reduced to flat planes and one-pixel separation. There are no cards,
because cards imply "independent items" and this product is about one ordered queue. Panes
are divided by lines, not gutters, so the eye reads a continuous board.

### Brand attributes

| Attribute | What it means in pixels |
|---|---|
| **Legible** | Body never below 15 px in ops, 13 px in dense data, 12 px absolute floor. Numbers in tabular mono so digits do not jitter as they tick. |
| **Unhurried** | No pulsing badges, no count-up animations, no confetti, no "live" glow. Urgency is a bar length, not a flashing thing. |
| **Operational** | Controls are small, square-cornered and always in the same place. The primary action is on the right, the destructive/escape is on the left. |
| **Honest** | States say what is true, including "we do not know" and "this failed". No hedging, no cheer. |
| **Shared** | The customer and the agent see the same jade, the same bar, the same words for a queue. The system is one product seen from two sides. |

### Anti-references — this must not look like

1. **The generic SaaS analytics dashboard.** Three KPI cards in a row, each with a soft
   shadow, a tiny sparkline and a green "+12 %" pill. We have no trends; we have a queue.
2. **The consumer chat widget.** A purple-to-blue gradient bubble, a 24 px radius on
   everything, an emoji in the greeting, "Hi there 👋 — how can we help?".
3. **The editorial AI page.** Cream background, serif display, terracotta accent, hairline
   rules under tracked all-caps eyebrows. Warmth here would read as marketing while a
   customer is stuck in a queue.
4. **The terminal aesthetic.** Near-black canvas, one acid green, decorative monospace
   labels, glow. Unreadable for eight hours and it makes the product look like a demo of
   itself.
5. **The helpdesk template.** A left rail of cards with avatar circles, a header per
   conversation, everything 12 px radius with a 0 4px 12px shadow.
6. **Anything with a mascot, a confetti moment, or a "seamless" claim.**

Rejected house-style tells, explicitly: tracked ALL-CAPS eyebrow labels; monospace used to
decorate non-numeric labels; "→" appended to button text; uniform rounded-card grids;
decorative gradient accents; illustrations in empty states.

---

## 2. Palette

Five neutral values carry planes and text (`bg`, `surface`, `text`, `text-muted`, `line`).
Two more exist because a flat interface needs a third plane and a boundary that is visible
without focus (`surface-sunken`, `line-strong`). Two signal hues (`accent`, `attention`) are
the only saturated colour in the product; if a screenshot reads as "colourful", it is wrong.

### Core tokens

| Token | Hex | Role | Where it appears |
|---|---|---|---|
| `bg` | `#EDF1F0` | Canvas | App background, rails, supervisor page, areas that hold no task. A cool mineral grey, deliberately not warm — the page must not feel like paper stock. |
| `surface` | `#FFFFFF` | Working plane | Transcript, tables, top bar, inputs, queue tiles, message bubbles. The brightest thing on screen is where work happens. |
| `surface-sunken` | `#E2E8E6` | Recessed plane | Table headers, the agent's own messages in the widget, the composer tray, skeleton blocks, the wait-bar track. |
| `text` | `#131E1C` | Primary text | Body, names, numbers, headings. Green-cast near-black, not neutral black. |
| `text-muted` | `#56635F` | Secondary text | Labels, timestamps, previews, units, helper lines. |
| `line` | `#C9D4D1` | Separator | 1 px row and pane dividers. Decorative only — never the only boundary of a control. |
| `line-strong` | `#74857F` | Control boundary | Inputs, selects, segmented controls, unfocused checkboxes. Reaches 3:1 so a control is visible without focus. |
| `accent` | `#0B6E5F` | Signal — go / live / primary action | Primary buttons, available state, focus ring, live indicator, unread count, links in the widget. Jade because "available" and "connected" are the product's two good states. |
| `attention` | `#B0341F` | Signal — elapsed / at risk | Wait bars past threshold, timer text over threshold, failed sends, overdue counts, "no agents available". Vermilion, used on ≤ 1 % of pixels. |

### Derived tints (explicit hex — no alpha in the system)

| Token | Hex | Role |
|---|---|---|
| `accent-tint` | `#E4F0ED` | Selected row, new-message flash, available chip fill, restored-connection banner |
| `attention-tint` | `#FBEDE7` | Assignment strip fill, overdue row wash, failed-message background |
| `wait-under` | `#8FA09B` | Wait bar, 0 → threshold |
| `wait-mid` | `#E7B5A3` | Wait bar, threshold → 2× threshold |
| `wait-over` | `#B0341F` | Wait bar, past 2× threshold (= `attention`) |
| `focus` | `#0B6E5F` | 2 px ring, 2 px offset in the colour of the plane beneath (= `accent`) |

### Colour rules

1. **One primary action per view.** It is `accent` filled, white text. Everything else is an
   outline or a text button.
2. **Attention is earned by time, not by category.** A row is never `attention` because it
   is high priority; only because it has waited. Priority is expressed by position and a
   text chip.
3. **Never colour a large field.** `attention-tint` is the widest red surface allowed
   (assignment strip, one failed message). No full-row red table stripes except via the
   3 px bar.
4. **No gradients. No translucency. No blur.** On a machine running this for eight hours
   plus a WebSocket, and for legibility over any host page, flat fills only.
5. **Status is never colour alone** — every pip has a word beside it and a fill pattern
   (filled / half / hollow) that survives greyscale.

### Measured contrast (WCAG 2.2, computed sRGB)

Text pairs — AA needs 4.5:1 for normal text, 3:1 for ≥ 24 px or ≥ 18.66 px bold.

| Pair | Ratio | Verdict |
|---|---|---|
| `text` on `surface` | **17.07:1** | AAA, all sizes |
| `text` on `bg` | **14.99:1** | AAA, all sizes |
| `text` on `surface-sunken` | **13.75:1** | AAA, all sizes |
| `text` on `accent-tint` | **14.62:1** | AAA, all sizes |
| `text` on `attention-tint` | **14.93:1** | AAA, all sizes |
| `text-muted` on `surface` | **6.28:1** | AA, all sizes |
| `text-muted` on `bg` | **5.51:1** | AA, all sizes |
| `text-muted` on `surface-sunken` | **5.06:1** | AA, all sizes |
| `text-muted` on `accent-tint` | **5.47:1** | AA, all sizes |
| `text-muted` on `attention-tint` | **5.49:1** | AA, all sizes |
| `accent` on `surface` | **6.16:1** | AA text; AA non-text |
| `accent` on `bg` | **5.64:1** | AA text |
| `accent` on `surface-sunken` | **4.96:1** | AA text |
| `attention` on `surface` | **6.26:1** | AA text |
| `attention` on `bg` | **5.49:1** | AA text |
| `attention` on `attention-tint` | **5.47:1** | AA text |
| White on `accent` (primary button) | **6.16:1** | AA text |
| White on `attention` (critical chip) | **6.26:1** | AA text |
| White on `text` (inverse chip) | **17.07:1** | AAA |
| `line-strong` on `surface` | **3.89:1** | Meets 1.4.11 for control boundaries |
| `line-strong` on `bg` | **3.41:1** | Meets 1.4.11 |
| `line` on `surface` | 1.52:1 | Decorative only — must never be the sole boundary of an interactive control |
| `wait-under` on `surface-sunken` | 1.9:1 | Bar is reinforcement; the number beside it is the accessible value |

Non-colour signal for every bar: the numeric wait is always printed to its right in `text`
or `attention`, and the bar carries a text alternative (see §7).

---

## 3. Typography

Two families, both on Google Fonts, both variable and already loaded by millions of pages —
no build step, no licence question.

| Family | Weights loaded | Role |
|---|---|---|
| **Archivo** (Omnibus-Type) | 400, 500, 600, 700 — variable, Latin subset | Everything that is words: display, body, labels, buttons, table text. A grotesque with a large x-height and open apertures that stays readable at 13 px in a table, with a slightly squared bowl that reads as signage rather than as a web default. |
| **IBM Plex Mono** (IBM) | 400, 500, 600 — Latin subset | Everything that is a number: timers, counts, waits, agent fractions, timestamps, message times, queue depths. |

**Rule: mono is a data channel, never a style.** If a string contains no digit, it is
Archivo. No mono labels, no mono buttons, no mono eyebrows. The two surfaces get their
board character from the numeric column, not from typing in a terminal font.

Fallbacks (must be in the stack, must be tested with webfonts blocked):

- sans: `Archivo, ui-sans-serif, system-ui, "Segoe UI", Roboto, Arial, sans-serif`
- mono: `"IBM Plex Mono", ui-monospace, "Cascadia Mono", Consolas, monospace`

Font features: `"tnum" 1` on every numeric element; `"zero" 1` for session short IDs and any
value mixing 0/O (short IDs only — not for body text).

### Roles

| Role | Family | Size / line-height | Weight | Tracking | Used for |
|---|---|---|---|---|---|
| **Display** | Archivo | 26 / 30 px (1.625 rem) | 600 | −0.02 em | Page title on the supervisor view, widget greeting. One per screen. |
| **Title** | Archivo | 21 / 26 px (1.3125 rem) | 600 | −0.01 em | Pane and section titles, empty-state headline. |
| **Body** | Archivo | 15 / 22 px (0.9375 rem) | 400 | 0 | Ops body, transcript, inputs. |
| **Body-lg** (widget) | Archivo | 17 / 24 px (1.0625 rem) | 400 | 0 | Customer transcript, widget UI text. Larger because it is read on a phone, one-handed, by someone who is not a user of this product. |
| **Data** | Plex Mono | 13 / 18 px (0.8125 rem) | 500 | 0 | Table numerals, waits in rows, agent fractions, timestamps. |
| **Data-sm** | Plex Mono | 12 / 16 px (0.75 rem) | 500 | 0 | 32 px dense rows, message times, inline counts. |
| **Numerals** | Plex Mono | 34 / 36 px (2.125 rem) | 600 | −0.01 em | Queue depth, total waiting. The one "big number" on the supervisor view. |
| **Countdown** | Plex Mono | 48 / 48 px (3 rem) | 700 | −0.02 em | Accept countdown. Exactly one instance, ever. |
| **Label** | Archivo | 12 / 16 px (0.75 rem) | 600 | +0.01 em | Column headers, field labels, status words. **Sentence case.** |
| **Caption** | Archivo | 12 / 16 px (0.75 rem) | 400 | 0 | Helper lines, system events, disclaimers. `text-muted`. |
| **Micro** | Archivo | 12 / 16 px (0.75 rem) | 500 | 0 | Chip text, badge text, button text under 14 px contexts. |

There is no size below 12 px. There is no size between 17 and 21, or between 34 and 48:
the gap is intentional so that hierarchy is unambiguous.

### Weights

- 700: countdown numerals only (it must win from three metres away on a wall screen).
- 600: titles, labels, emphasis, the active button, big numbers.
- 500: data at small sizes, dense table names, chips.
- 400: prose, secondary text, widget body.

No italics anywhere; no underlines except actual links in the widget transcript.

### Measure and line rules

- Ops transcript: max **62 ch** (≈ 560 px at 15 px), single column, left-aligned, never
  centred.
- Widget transcript: max **38 ch** (≈ 330 px at 17 px).
- Supervisor table cells: one line by default, two maximum, then truncate with an ellipsis
  and a `title`. Numbers never truncate — they get the column width they need.
- Line-height never drops below 1.33 on text, 1.0 on numerals. Body copy is never tighter
  than 1.4.
- Paragraph spacing: 12 px between paragraphs, no first-line indent.

### Numeric formatting (non-negotiable)

- Timers in tables, strips and tiles: `m:ss` under ten minutes, `mm:ss` above, always
  zero-padded, always in a fixed slot (44 px at 13 px, 60 px at 48 px) so digits never
  reflow the row.
- Prose uses natural language: "waited 4 min", never "04:12".
- Clock times: 24-hour `HH:MM`, `text-muted`, 12 px, right-aligned in a 40 px slot. The
  supervisor's queue-arrival column uses `HH:MM:SS`, because several chats routinely arrive
  inside the same minute.
- Fractions: `2/3`, no spaces, slash is the only separator allowed.
- Percentages and counts: no thousands separator below 1000, `1,204` above.
- Units are `Caption` colour, never superscript: `4 min`, not `4min` or `4ᵐⁱⁿ`.

---

## 4. Layout

### 4.1 The shell

Ops surfaces use one shell: a 56 px top bar, then a body filling the rest of the viewport
(viewport height minus 56 px). **Exactly one scroll container per view at ≥ 1024 px** — the
page itself never scrolls; panes do. That keeps the availability control and the queue totals
permanently visible and avoids the two-scrollbar confusion that makes dashboards feel loose.

Panes are separated by a 1 px `line` separator, not by gaps. There are no cards and no
gutters between panes at the outer level. Inner content uses the 8 px grid.

### 4.2 Grid

- **Ops:** 12 columns inside a pane, 16 px gutter, 20 px pane padding. Fluid, no max-width on
  the board.
- **Supervisor tables:** fixed row height and a fixed width on every numeric column, so the
  two tables in the board line up horizontally and a value in one can be compared with a
  value in the other by scanning a single band across the screen.
- **Widget:** one column, 16 px side padding, no grid.

### 4.3 Density modes

Three modes, named, never mixed inside a pane:

| Mode | Row height | Cell padding | Text | Used by |
|---|---|---|---|---|
| `compact` | 32 px | 8 px vertical / 12 px horizontal | 13 px | Supervisor waiting table, agent table |
| `standard` | 44 px | 12 px vertical / 16 px horizontal | 15 px | Agent conversation list, assignment strip, settings rows |
| `touch` | 56 px | 16 px | 17 px | Customer widget (all widths); all of ops below 768 px |

### 4.4 How the agent console and the supervisor dashboard differ

They are not the same page with different widgets. They differ because one holds state and
the other holds comparison.

| | Agent console | Supervisor dashboard |
|---|---|---|
| Shape | Three fixed rails, one conversation at a time | One full-width board: a queue strip over two tables |
| Row height | 44 px (conversation list), 15 px body | 32 px, 13 px data |
| Density driver | Reading comfort for prose you are writing a reply to | Number of rows compared per second |
| Scroll | Transcript scrolls; rails fixed | Both tables scroll independently; strip and headers fixed |
| Colour load | `accent` on the status control and the Accept button only | `accent` only on the live dot and a selected queue; `attention` on the wait bars |
| Interaction | One primary action at any moment | No primary action; sorting and selection only |
| Failure mode | Missed message, wrong conversation | Unnoticed queue, unnoticed agent |
| Type | 15 px body, 44 px countdown | 13 px data, 34 px queue depth |

Consequence: the supervisor board shows ~14 waiting chats and ~20 agents without scrolling
at 1440×900. The agent console shows ~8 conversations in its rail and a comfortable
transcript. Same tokens, same bar, different instrument.

### 4.5 Alignment rules

- Time is always **right-aligned and rightmost** in any row or tile. It forms a single
  vertical column of `mm:ss` down every list — the "time rail".
- Names and labels are left-aligned. Numeric columns are right-aligned. Mixed columns are
  never centred; centring is reserved for empty states and system event lines.
- Buttons: primary action rightmost; the escape (Send back, Cancel) to its left; the row of
  actions is aligned to the pane's right padding.
- The wait bar is full-bleed on the **bottom edge** of a row/tile, 3 px, no rounded ends, no
  inset. Bars across rows therefore form a continuous ruled field of lengths — the board's
  one decorative feature, and it is data.
- Priority occupies a fixed 26 px slot at the far left of a waiting row, so queue names and
  waits align down the table.
- Everything sits on 4 px; outer edges and pane padding sit on 8 px.

---

### 4.6 Wireframes

Character-drawn, not pixel-drawn. Widths in the annotations are the contract.

#### A. Customer widget — desktop (panel anchored to a host page)

Panel: 380 × 620 px, anchored bottom-right with a 24 px inset, radius 16 (see §10), the only
elevated object in the product. Never full-page on desktop.

```
 (floating panel; host page fills the viewport behind it. Not drawn here.)
 ┌───────────────────────────────────────────┐
 │ Support · Billing                     ×   │ 56  accent fill, white, 15/600
 ├───────────────────────────────────────────┤
 │ Waiting for an agent              0:42    │ 44  surface-sunken, mono 13
 ├───────────────────────────────────────────┤
 │                                           │
 │                  ┌──────────────────────┐ │ own message
 │                  │ My card was          │ │ sunken, r-8, 17/24
 │                  │ declined again.      │ │ right-aligned
 │                  │                 14:02│ │ mono 12, muted
 │                  └──────────────────────┘ │
 │                                           │
 │ ┌────────────────────┐                    │ agent message
 │ │ Which invoice?     │                    │ surface + 1 px line
 │ │               14:03│                    │ left-aligned
 │ └────────────────────┘                    │
 │                                           │
 │          — Sam joined the chat —          │ 12 muted, centred
 │                                           │
 ├───────────────────────────────────────────┤
 │ ┌────────────────────────────────────┐    │ 48  composer, 17 px text
 │ │ Message…                           │    │ 1 px line-strong, r-6
 │ └────────────────────────────────────┘    │
 │                                [  Send  ] │ 44  accent
 └───────────────────────────────────────────┘
```

Bubbles: own message `surface-sunken`, right-aligned; agent message `surface` + 1 px `line`,
left-aligned. Measure 38 ch.

#### B. Customer widget — 360 px (full sheet)

Full viewport: `100dvh`, no radius and no shadow (it is the page, not a panel — see §10).
Header and composer pinned; only the transcript scrolls; composer sits above
`safe-area-inset-bottom`.

```
 ┌──────────────────────────────┐
 │ Support · Billing          × │ 56  sticky, accent
 ├──────────────────────────────┤
 │ Waiting for an agent    0:42 │ 44  mono, right, tabular
 ├──────────────────────────────┤
 │                              │  ↑
 │       ┌─────────────────────┐│  │  own: sunken, right
 │       │ My card was         ││  │  17/24, r-8
 │       │ declined again.     ││  │
 │       │                14:02││  │
 │       └─────────────────────┘│  │
 │                              │  │
 │ ┌────────────────┐           │  │  agent: surface + line
 │ │ Which invoice? │           │  │
 │ │          14:03 │           │  │
 │ └────────────────┘           │  │
 │                              │  │
 │   — Sam joined the chat —    │  ↓  12 muted, centred
 ├──────────────────────────────┤
 │ ┌──────────────────────────┐ │ 48  composer, 17 px
 │ │ Message                  │ │     16 px min prevents iOS zoom
 │ └──────────────────────────┘ │
 │ [          Send          ]   │ 48  full-width accent
 ├──────────────────────────────┤
 │ safe-area-inset-bottom       │
 └──────────────────────────────┘
   0                            360
```

#### C. Agent console — desktop 1440 × 900

Columns: 280 rail · fluid centre (min 480, measure-capped at 62ch) · 300 context.
Rails are `bg`, centre is `surface`, dividers 1 px. No outer page scroll.

```
┌────────────────────────────────────────────────────────────────────────────────────────────┐
│ Contact Center        ● Available ▾        2 of 3 chats      ◉ Live  12:04:31              │ 56
├──────────────────────────┬───────────────────────────────────────────────┬─────────────────┤
│ My chats  3              │ Ada Kowalski · Billing · P2                   │ Customer        │
│                          │ waiting since 12:02 · 02:14                   │ ada.k@mail      │
│▌Ada K.                   │ ───────────────────────────────────────────── │ since Mar 2024  │
│   2 unread               │▌New chat · Billing · P1                       │                 │
│    04:31                 │ Accepts automatically in          0:18        │ Skills          │
│                          │ ████████████████████░░░░░░░░░░░░░░░░░░░       │ billing, plans  │
│  Marco P.                │ [ Accept ]    [ Send back to queue ]          │                 │
│    12:08                 │ ───────────────────────────────────────────── │ 2 prior chats   │
│                          │                                               │                 │
│  Lena F.                 │ Sam · 14:02                                   │ ─────────────   │
│    00:44                 │ I can change the card on that invoice.        │ This account    │
│                          │                                               │ has email only. │
│                          │ Ada · 14:03                                   │ No order history│
│                          │ It's the March one, INV-2041.                 │                 │
│                          │                                               │                 │
│                          │                                               │                 │
│                          │                                               │                 │
│                          │ ───────────────────────────────────────────── │                 │
│                          │ Message Ada…                 [  Send  ]       │                 │
│                          │ ⌘↩ to send · ↩ for a new line                 │                 │
├──────────────────────────┴───────────────────────────────────────────────┴─────────────────┤
└────────────────────────────────────────────────────────────────────────────────────────────┘
  280                            fluid, measure 62ch                             300
```

Annotations: assignment strip is **docked in the transcript pane**, not a modal — it must
never cover the composer of the conversation in progress. Countdown 48 px mono. Wait bar
under the countdown is the 3 px primitive at full width.

#### D. Agent console — 360 px

Single column. A 44 px segmented switcher replaces the rails (Chats / Chat / Customer).
Nothing is removed; only the arrangement changes.

```
┌──────────────────────────────┐
│ ☰ Contact Center   ● Avail.  │ 56  status pill 44×32
├──────────────────────────────┤
│  Chats  ·  Chat  ·  Cust.    │ 44  segmented, active underline
├──────────────────────────────┤
│▌New chat · Billing · P1      │    attention-tint + 2 px edge
│ Accepts in              0:18 │ 48 mono
│ ███████████░░░░░░░░░░░░░░░░  │ 3 px bar
│ [ Accept ]    [ Return ]     │ 44 + 44
├──────────────────────────────┤
│ Ada Kowalski · 02:14         │ 15/600 + mono
│                              │
│ Sam · 14:02                  │
│ I can change the card…       │
│                              │
│ Ada · 14:03                  │
│ It's the March one.          │
├──────────────────────────────┤
│ [ Message Ada… ] [ Send ]    │ 48 composer + 48 send
└──────────────────────────────┘
```

#### E. Supervisor dashboard — desktop 1440 × 900

Queue strip: 4 equal tiles, 96 px, separated by 1 px lines, no radius. Body: waiting table
(1fr) + agent table (380). Both tables use `compact` rows.

```
┌───────────────────────────────────────────────────────────────────────────────────────────┐
│ Contact Center · Supervisor        ◉ Live · 4 queues · 12 agents                          │ 56
├──────────────────────┼──────────────────────┼──────────────────────┼──────────────────────┤
│ Billing              │ Sales                │ Onboarding           │ Retention            │ 96
│ 3                    │ 0                    │ 1                    │ 2                    │ 34 mono
│ waiting              │ waiting              │ waiting              │ waiting              │ 12 muted
│ 04:12 longest        │ —                    │ 01:30                │ 07:58                │ 13 mono
│ 2/5 agents           │ 0/2 agents           │ 1/3 agents           │ 1/2 agents           │ 12 muted
│███████░░░░░░░░░░░░░░ │                      │███░░░░░░░░░░░░░░░░░░ │█████████████████████ │ 3 px bar
├──────────────────────┼──────────────────────┼──────────────────────┼──────────────────────┤
│ Waiting chats  12 · oldest 07:58               Priority, then wait │ Agents 12            │ 40
├────────────────────────────────────────────────────────────────────┼──────────────────────┤
│ P   Queued    Queue       Skill        Waited                      │ name       state  ch │ 28
├────────────────────────────────────────────────────────────────────┼──────────────────────┤
│ P1  12:00:08  Retention   retention     07:58  ███████████████████ │ Ada K.     avail   2 │ 32
│ P1  12:03:11  Billing     billing       04:12  ███████████░░░░░░░░ │ Marco P.   busy    3 │
│ P2  12:04:27  Billing     billing       02:40  ███████░░░░░░░░░░░░ │ Lena F.    off     0 │
│ P2  12:05:12  Onboarding  onboarding    01:30  ███░░░░░░░░░░░░░░░░ │ Sam O.     avail   1 │
│ P3  12:05:41  Billing     billing       00:41  █░░░░░░░░░░░░░░░░░░ │                      │
│                                                                    │ 1 at capacity        │
└────────────────────────────────────────────────────────────────────┴──────────────────────┘
                                                                                 380
```

The bar is drawn as a trailing block here for legibility; it renders as a 3 px rule on the
row's bottom edge (§4.5), so a table column of lengths reads down the whole board.

Annotation on the layout: the agent table is a **second column**, not a card row above the
table, because "who is at capacity" and "what is waiting" are read together.

#### F. Supervisor dashboard — 360 px

Stacked sections with sticky 36 px headers. The comparison axis (wait) survives as the bar;
columns that only exist to compare widen nothing and are dropped.

```
┌──────────────────────────────┐
│ Contact Center       ◉ Live  │ 56
├──────────────────────────────┤
│ Queues 4 · 12 online         │ 36  sticky
├──────────────────────────────┤
│ Billing                  3 w │ 64 per queue row
│ 04:12 · 2/5 agents           │ 13 mono
│ ████████░░░░░░░░░░░░░░░░░░   │ 3 px
├──────────────────────────────┤
│ Retention                2 w │
│ 07:58 · 1/2 agents           │ attention text
│ ██████████████████████████   │
├──────────────────────────────┤
│ Waiting 12 · oldest 07:58    │ 36  sticky
├──────────────────────────────┤
│ P1  Retention           07:58│ 44
│ ██████████████████████████   │
│ P1  Billing             04:12│
│ ████████████░░░░░░░░░░░░░░   │
├──────────────────────────────┤
│ Agents 12 · 3 available      │ 36  sticky
├──────────────────────────────┤
│ Ada K.      ● available  2/3 │ 44
│ Marco P.    ◐ busy       3/3 │
└──────────────────────────────┘
```

---

## 5. Space, radius, border, elevation

### Spacing (px, all multiples of 2; 4 within text, 8 between blocks)

| Token | Value | Use |
|---|---|---|
| `space-2` | 2 | Bar height inset, hairline nudges |
| `space-4` | 4 | Icon-to-text, pip-to-word, chip inner |
| `space-6` | 6 | Tight label-to-value |
| `space-8` | 8 | Inside a row, table cell vertical, compact groups |
| `space-12` | 12 | Button padding vertical, paragraph gap |
| `space-16` | 16 | Default gap between elements; pane side padding at < 1200 |
| `space-20` | 20 | Pane padding (desktop) |
| `space-24` | 24 | Section separation, widget panel inset |
| `space-32` | 32 | Between major blocks in an empty state |
| `space-40` | 40 | Pane top offset for first content block |
| `space-48` | 48 | Empty-state vertical rhythm |
| `space-64` | 64 | Widget scroll-end padding (last message clears the composer) |

No other values. If a layout needs 18 px, the layout is wrong.

### Radius

| Token | Value | Use |
|---|---|---|
| `r-2` | 2 px | Wait bars, sheet grab handle |
| `r-4` | 4 px | Chips, badges, small buttons (compact mode) |
| `r-6` | 6 px | Buttons, inputs, panels, popovers in ops, transcript pane |
| `r-8` | 8 px | Message bubbles |
| `r-16` | 16 px | Widget panel and popover only (§10) |
| `r-full` | 999 px | Status pill, avatar-less pip, unread count |

Deliberately small in ops. Large radii read as consumer software; 6 px reads as an
instrument. Rows themselves are square — a row is not a card.

### Border

- 1 px `line` for every separator: table rows, pane dividers, table header underline.
- 1 px `line-strong` for interactive boundaries: inputs, selects, segmented control tracks.
- 2 px `accent` left edge on the **active conversation row**; 2 px `attention` left edge on
  the **assignment strip** and a **failed message**. These two are the only 2 px rules.
- No border under a heading, no double rules, no "bracketed" corners.
- Focus: 2 px `accent` ring with a 2 px offset in the colour of the plane beneath. Never
  remove an outline; never use a glow or a shadow as focus.

### Elevation / material

Two levels only.

| Token | Value | Allowed on |
|---|---|---|
| `e-0` | none | Everything in ops, all tables, all rows, all bars. |
| `e-1` | `0 1px 2px rgba(19,30,28,.08), 0 8px 24px rgba(19,30,28,.10)` | The customer widget panel; transient popovers (status menu, conversation context on narrow screens). |

Material rules:

- No image, no texture, no illustration, no gradient, no transparency, no backdrop blur.
- Depth is communicated by three surface steps (`bg` → `surface` → `surface-sunken`) and a
  1 px line. That is the whole "material".
- Elevation never changes on hover or focus. A thing does not lift when you point at it.
- No toast layer. Anything that needs to interrupt sits in the layout (see §7).

---

## 6. Motion

Motion communicates **insert and removal**, never delight, never emphasis.

| Token | Duration | Easing | Applied to |
|---|---|---|---|
| `dur-0` | 0 ms | — | State colour changes, focus ring, hover |
| `dur-1` | 120 ms | `cubic-bezier(.05,.7,.1,1)` | New-message background flash (one time, tint → transparent), unread count update |
| `dur-2` | 180 ms | `cubic-bezier(.05,.7,.1,1)` | Assignment strip in/out (8 px slide + opacity), banners, popovers, row insert height |
| `dur-3` | 260 ms | `cubic-bezier(.3,0,.8,.15)` | Rail collapse at < 1024, mobile sheet, context drawer |
| `dur-tick` | 1000 ms **linear** | linear | Countdown bar width, wait bar width when it advances |
| `dur-snap` | 400 ms **linear** | linear | Wait bar width when a refresh jumps the value |
| `dur-spin` | 900 ms | linear, infinite | Connection spinner only |

Easing set is exactly two curves: `ease-enter: cubic-bezier(.05,.7,.1,1)` and
`ease-exit: cubic-bezier(.3,0,.8,.15)`, plus `linear`. No bounce, no overshoot, no spring.

**May animate:** the bars (they are the data), the assignment strip entering and leaving,
banners, popovers, a row being inserted, the active-row indicator sliding between rows,
the spinner.

**Must not animate:** numbers (no count-up, no rolling digits — a supervisor reading a
counter must see the true value on the first frame), page transitions, elevation, background
colours on hover, avatars, table sort, "new item" horizontal slides longer than 8 px,
anything that loops besides the spinner and the bars.

**Reduced motion (`prefers-reduced-motion: reduce`):**

- All transforms removed; enter/exit become a `dur-1` opacity change at most.
- Bars snap to their value with no transition and no interpolation.
- Spinner becomes a static three-dot glyph with the text "Reconnecting".
- The new-message flash becomes a 1 px `accent` left edge for 2 s instead of a fade.
- Rounding: nothing depends on motion to be understood. Every animated change has a textual
  counterpart already on screen (a number, a label).

No element flashes more than once per state change (WCAG 2.3.1). Nothing blinks at a rate
above 3 Hz.

---

## 7. Component vocabulary

Only these. There is no modal dialog except a destructive confirmation, no toast, and no
tooltip carrying information a user needs to act.

### 7.1 Availability control (agent only)

Pill, 36 px tall, `r-full`, 1 px `line-strong`, `surface` fill; 8 px pip + 15/500 word +
6 px chevron.

| State | Pip | Fill | Word | Menu sub-line |
|---|---|---|---|---|
| Available | filled `accent` | `surface` | Available | "Chats can be routed to you" |
| Busy | half-filled `text-muted` (pip split horizontally) | `surface` | Busy | "No new chats until you switch back" |
| Offline | hollow, 1.5 px `line-strong` | `surface` | Offline | "Your open chats stay open; new chats skip you" |
| Changing | spinner replaces pip | `surface` | "Updating…" | — |
| Confirm offline | as Offline | `attention-tint` | "Offline with 2 chats?" | "You keep your open chats. They stay yours until you close them." |

Rules: the control is always visible — top bar on desktop, 44×32 pill on mobile. It is
optimistic and reverts with a 1-sentence inline message if the STOMP acknowledgement fails.
Changing to Offline with active chats requires one confirmation, never a modal: the menu
itself expands to the confirm state.

### 7.2 Assignment strip (agent)

Docked at the top of the transcript pane. `attention-tint` fill, 1 px `wait-over` border
(no alpha anywhere in the system), 2 px `attention` left edge, `r-6`. Pushes transcript
content down with `dur-2`.

Anatomy: line 1 `15/600` "New chat · Billing" + priority chip right; line 2 countdown
`48/700` mono right-aligned with a 3 px bar under it, full width; action row: Accept
(`accent` fill, 44 px, right) and "Send back to queue" (outline, 44 px, left of it).

| State | Behaviour |
|---|---|
| Incoming | Countdown ticks every second; Accept is focused only if the composer is empty and the user has not typed in the last 3 s. Otherwise focus stays where it is. |
| Accepting | Both buttons disabled, Accept label "Accepting…", pressed state held. |
| Accepted | Strip collapses `dur-2`; conversation becomes active; a system line "You joined this chat" is inserted. |
| Timed out | Strip turns `surface-sunken`, `attention` removed, copy "Reassigned — no one accepted in time.", collapses after 1.8 s. Never a red flash. |
| Error | "...couldn't accept this chat. It may already be assigned to someone else." + Retry. |

Never a modal. Never a full-screen overlay. Never sound.

"Send back to queue" exists only if Phase 2/3 expose an explicit decline endpoint. If it does
not, drop the button rather than fake it: the strip keeps one action and the timeout becomes
the only refusal path, which makes the countdown the whole point of the component.

### 7.3 Conversation row (agent)

44 px. The row is square — no radius, no card. Active: `accent-tint` fill + 2 px `accent`
left edge. Unread: a 20 px `r-full` `accent` count badge and the name at weight 600.

Left: name (15/500, truncate at 18 ch). Second line: last message preview, 12/400 `muted`,
one line. Right: elapsed since last message, mono 12, `muted`, right-aligned in a 44 px slot.
No wait bar here: **the 3 px bar only ever means that a customer is waiting**, so it appears
in the queue tile, the supervisor waiting row and the assignment strip — never on a
conversation the agent already owns. Unread state is carried by the count badge, not a bar.

Empty (no chats): the rail keeps its header ("My chats · 0") and shows one centred line:
"No chats assigned. You're available." No illustration.

### 7.4 Transcript

Single column, 62 ch measure, 20 px between turns, 8 px between messages in the same turn.

- Author line: 12/600 name + 12 mono time, both `muted`, 8 px gap, one line above the block.
- Message text: 15/22 `text` in ops; 17/24 in the widget.
- Own message: `surface-sunken` block, `r-8`, 12/16 padding, right-aligned in the widget,
  left-aligned in ops (ops keeps one reading axis; the customer's alignment moves because
  the widget only has two people in it).
- System event line: centred, 12/16 `muted`, 12 px vertical margin, em-dash framed
  (`— Sam joined the chat —`). No icon, no chip.
- Timestamps: right-aligned in a 40 px slot at the block's top-right, never inside the
  sentence.

States: `sending` (full-contrast text, 12/`muted` "Sending" beneath the block — never reduced
opacity, which would drop the text below AA), `failed` (2 px `attention` left edge,
`attention-tint` block, "Not sent." + "Retry" text button beneath), `received`, `system`.

Empty (chat selected, no messages): "No messages yet. Say hello." — 15/400 muted, centred.

### 7.5 Composer

Min-height 48 px, auto-grows to 160 px (≈ 6 lines) then scrolls. `1px line-strong`, `r-6`;
focused → 2 px `accent` ring at 2 px offset. Send is a 44×44 `accent` square, `r-6`,
`r-full` in the widget on mobile.

**Key behaviour (deliberate difference between the two products):**

- **Widget:** `Enter` sends, `Shift+Enter` newline. The customer expects chat.
- **Ops:** `⌘/Ctrl+Enter` sends, `Enter` is a newline. The cost of a misdirected message to a
  customer is higher than one extra key. The hint sits under the composer at 12/400 `muted`:
  "⌘↩ to send · ↩ for a new line" (Windows: "Ctrl+↩").

| State | Rendering |
|---|---|
| Empty | Send disabled: `accent` at 40 % is not allowed (no alpha) — use `surface-sunken` fill with `text-muted` glyph, `line` border. |
| Ready | Send `accent`, white glyph. |
| Disabled — no chat | Entire composer at `surface-sunken`, placeholder "Select a conversation to reply", no focus. |
| Disabled — customer gone | Placeholder "The customer left. This conversation is read-only." |
| Reconnecting | Composer stays enabled and usable, but the send control shows the queued state: label "Queued", disabled until connected. Text is never lost. |
| Sending | Send shows a 900 ms spinner; text region locks for 300 ms max. |
| Failed | Send returns enabled, the message keeps its own failed block with Retry. The draft is not cleared. |
| At limit | 2000 characters; a counter appears at 1800 ("1,842/2,000", mono, `muted`, `attention` at 2000), Send disables at 2000. |

### 7.6 Wait bar (the primitive)

3 px, full-bleed on the bottom edge of a row or tile, `surface-sunken` track, no radius
(`r-2` on the outer cap only if it is a standalone tile).

| Tier | Fill | Meaning |
|---|---|---|
| Under threshold | `wait-under` | Waiting, normal |
| Threshold → 2× | `wait-mid` | Waiting, watch it |
| Past 2× | `wait-over` | Waiting too long |

Width = `min(waited / (2 × threshold), 1)`. It ticks with `dur-tick` linear. Accessible name
is always present on the row: "Waited 4 min 12 s", plus "over threshold" when applicable.
The bar is never the only carrier of the value.

### 7.7 Queue tile (supervisor)

96 px, no radius, no shadow, 1 px right divider, 20 px padding. Content: queue name
(15/600 `text`), depth (34/600 mono), the word "waiting" (12/400 `muted`), longest wait
(13 mono, right), agents available/total (12/400 `muted`), 3 px wait bar at the bottom.

| State | Rendering |
|---|---|
| Normal | As above |
| Empty | Depth `0` in `muted`; longest wait `—` (em dash, not "0:00"); bar track only |
| No agents available | The agent fraction turns `attention`; a `attention-tint` top border (2 px) marks the tile. The depth number stays `text` — the number is not the emergency, the absence of agents is. |
| Selected | `accent-tint` fill, 2 px `accent` bottom edge replaces the bar |

More than four queues: the strip becomes horizontally scrollable with the same tile width
(min 240 px); never wraps to a second row.

### 7.8 Waiting row (supervisor)

32 px, `compact`, full-bleed `surface`. Columns, left to right: priority chip (26 px slot),
arrival time `HH:MM:SS` mono 12 `muted`, queue name 13/500, required skill 12/400 `muted`,
waited mono 13 right-aligned in a 44 px slot, then the bar on the row's bottom edge.

| State | Rendering |
|---|---|
| Normal | As above |
| Past 2× threshold | Waited value in `attention` at 600; bar `wait-over`; row background stays `surface` |
| Row interaction | None. There is no supervisor transcript view — only participants may read a chat — so the row is metadata only, with no hover state and no cursor change. |
| Empty | One centred row, 44 px: "No chats waiting. 2 agents are available in Billing." |

Priority changes are carried by the chip column alone. No thicker rule, no extra gap at the
P1/P2 boundary: every table in the product is one continuous ruled field, and adding emphasis
to a boundary would make a 14-row table read as three small tables.

Sort is stated once, in the header bar: "Priority, then wait" at 12/400 `muted`, right-aligned
against the agent pane. No sort arrows, no column-click sorting: the routing order is the
product's order, and letting a supervisor re-sort invites them to think it changes the queue.

### 7.9 Agent row (supervisor)

32 px, `compact`. Name 13/500 left (truncate 18 ch) → status pip + word 12 → skills 12
`muted` (dropped below 1200 px) → chats `3/3` mono 13 right.

| State | Rendering |
|---|---|
| Available | filled `accent` pip, "available" |
| Busy | half pip `text-muted`, "busy" |
| Offline | hollow pip, "offline"; the whole row's text drops to `text-muted` |
| At capacity | Fraction is `text` at 600 weight plus the word "full" 12 `muted`; **not** red. Capacity is a fact, not a failure. |
| No agents at all | The table body is one centred row, 32 px taller: "No agents are online." |

### 7.10 Connection banner

32 px, full width, sits **above** the pane content and below the top bar; never overlaps
content and never covers the composer (WCAG 2.4.11). `surface-sunken` fill, 1 px `line`
bottom, no icon except the 12 px spinner.

| State | Copy | Action |
|---|---|---|
| Live | hidden | — |
| Reconnecting | "Reconnecting…" + spinner | none (auto) |
| Offline > 10 s | "Connection lost. Live updates are paused." | "Retry" 32 px outline |
| Restored | "Live again" on `accent-tint`, auto-collapses after 3 s | — |

During Reconnecting, timers keep running from the server-authoritative deadline; the UI
never freezes them, because a frozen timer is a lie.

### 7.11 Empty states

Pattern: 21/600 headline, one 15/400 `muted` line ≤ 44 ch, at most one action, vertically
centred in its pane, no illustration, no icon larger than 16 px.

Components never used to fill one: shuffled placeholder rows, "coming soon", sample data.

### 7.12 Loading skeletons

Only for a first load of a pane. Three rows at the pane's density, `surface-sunken` blocks,
`r-4`, **no shimmer** (shimmer is decorative motion and it reads as a template). A 1 px
indeterminate `accent` line runs under the pane header, 900 ms linear, until data arrives.
Beyond 8 s the skeleton is replaced by the pane's error state with Retry. Realtime updates
never show a skeleton — they insert a row.

### 7.13 Inline notice

The only interruption. 1 px `line`, `r-6`, `surface-sunken`, 12/16 text, appears inside the
pane that owns the problem: under the assignment strip, above the composer, under the status
control. Max one at a time. Variants: neutral (`line`), attention (2 px `attention` left
edge). Never floats, never auto-dismisses if it contains an action.

### 7.14 Not in the system

No toasts, no modals (except "Close this chat? The customer will see it closed."), no
accordions, no tabs inside panes, no dropdowns deeper than one level, no tooltips for
critical values, no charts (we have no time series), no avatars (no images are stored), no
per-row context menus until an endpoint exists.

---

## 8. Voice and copy

### Voice

Plain, specific, second person, present tense. Says what happened and what to do next.
No exclamation marks, no emoji, no "Oops"/"Uh oh"/"Whoops", no "seamless", "unlock",
"elevate", "empower", "supercharge". No sentence that exists only to reassure.

Sentence case for everything, including button labels and column headers. No ALL CAPS
labels. Numbers over adjectives ("3 chats waiting", never "several chats waiting").

### Strings

**Agent status control**

- Available — "Chats can be routed to you"
- Busy — "No new chats until you switch back"
- Offline — "Your open chats stay open; new chats skip you"

**Empty states**

- Agent, nothing assigned — "No chats assigned. You're available."
- Supervisor, queue empty — "No chats waiting. 2 agents are available in Billing."
- Supervisor, no staff — "No agents are online. 3 chats are waiting; the oldest has waited
  7 min 58 s."

**Waiting (widget)**

- "Waiting for an agent" on the left with the elapsed "0:42" right-aligned in the same 44 px
  strip (no sentence joins them; the strip is two aligned values, not prose)
- Long wait (> 2 min): "Still waiting. An agent will pick this up in order."

**Errors**

- Send failed — "Not sent. Your message is still here." + [Retry]
- Accept failed — "Couldn't accept this chat. Someone else may have taken it."
- Connection — "Connection lost. Live updates are paused." + [Retry]
- Timed out — "Reassigned. No one accepted in time."

**Gone / read-only**

- "The agent left the chat. Your request is back in the queue."
- "This chat was closed. You can start a new one."

### Microcopy rules

- Buttons are verbs in sentence case: "Send", "Accept", "Send back to queue", "Retry" —
  never "Submit", never "OK", never with an arrow.
- Placeholders state the action, not a mood: "Message Ada", "Type your message".
- Never say "SLA", "breach", "priority 1 incident", "ticket", "case" unless the backend
  models it. The product word is "chat" and "queue".
- Time is stated in the same units on both sides: the agent sees "02:14", the customer sees
  "2 min" — same duration, audience-appropriate format.

---

## 9. Responsive principles

Breakpoints: `360–479` compact · `480–767` small · `768–1023` medium · `1024–1439` wide ·
`≥ 1440` full.

**Support statement:** the ops surfaces are desktop products. The agent console is fully
supported from 1024 px; 768–1023 is supported with the context rail collapsed into a
drawer; below 768 it is a single-column view with a switcher, because an agent on a phone is
an edge case but must not be broken. The widget is mobile-first and designed at 360 px
before 380 px.

Rules:

1. **Reflow, never shrink.** Text does not drop below 13 px for data or 15 px for prose;
   panels do not scale down. When space runs out, something moves or is dropped — never
   scaled.
2. **Time survives every breakpoint.** The countdown, the wait and the oldest-wait figure are
   never hidden, never truncated, never the first thing dropped.
3. **The composer is always reachable.** Pinned to the visual viewport bottom, above
   `env(safe-area-inset-bottom)`, and it rises with the on-screen keyboard (`dvh`, not
   `vh`). The transcript scrolls behind it; the last message always clears 64 px.
4. **Touch targets.** 44×44 at < 768 px and in the widget at every width. Desktop ops may use
   32×32, still above the 24 px WCAG 2.2 minimum.
5. **Hover is never the only affordance.** Every state shown on hover is reachable by focus.
6. **Tables do not become cards.** At < 768 the supervisor tables become one-line rows that
   keep the wait bar and the time rail; columns that exist only for comparison (skills)
   drop out. Restacking into cards would destroy the comparison the screen exists for.
7. **No horizontal page scroll.** Absolutely none — a horizontally scrolling board is a
   broken board. Individual panes may scroll horizontally with a frozen first column
   (supervisor waiting table between 768 and 1023 px only).

---

## 10. The one intentional exception

**The customer widget panel: the only object allowed `r-16` and `e-1`.**

Everything in the system is flat, square, 6 px at most. The widget — and only the widget,
plus the popovers it shares the elevation token with — is a rounded, floating panel.

Rationale, and why it is not a leak:

- The widget is the only surface we do not control the backdrop of. It may sit on a white
  marketing page, a photography hero, or a dense form. Elevation is the only reliable way to
  separate our panel from a page we have never seen; a 1 px border alone disappears on a
  busy background.
- It is the only surface that is a *guest*. Every ops surface owns its viewport. The visual
  difference encodes that ownership, which is honest rather than decorative.
- Its type is one step larger (17 px body, 56 px touch rows) for the same reason the radius
  is larger: it is used one-handed, on a phone, by someone who is not a trained operator of
  this product.
- The exception is bounded by a rule: the moment the widget goes full-screen at ≤ 767 px it
  loses the radius and the shadow. The panel is only a panel when it is floating. No other
  component may borrow `r-16` or `e-1`.

(For completeness: there is no responsive exception. The supervisor table restacks at
< 768 px like everything else; see §9.6.)

---

## 11. Token index

Everything a stylesheet needs, in one place. Names are the contract; map them to custom
properties or theme objects without renaming.

| Group | Token | Value |
|---|---|---|
| Colour | `bg` | `#EDF1F0` |
| | `surface` | `#FFFFFF` |
| | `surface-sunken` | `#E2E8E6` |
| | `text` | `#131E1C` |
| | `text-muted` | `#56635F` |
| | `line` | `#C9D4D1` |
| | `line-strong` | `#74857F` |
| | `accent` | `#0B6E5F` |
| | `accent-tint` | `#E4F0ED` |
| | `attention` | `#B0341F` |
| | `attention-tint` | `#FBEDE7` |
| | `wait-under` | `#8FA09B` |
| | `wait-mid` | `#E7B5A3` |
| | `wait-over` | `#B0341F` |
| Type | `font-sans` | Archivo |
| | `font-mono` | IBM Plex Mono |
| | `display` | 26/30, 600, −0.02em |
| | `title` | 21/26, 600, −0.01em |
| | `body` | 15/22, 400 |
| | `body-lg` | 17/24, 400 |
| | `data` | 13/18, mono 500 |
| | `data-sm` | 12/16, mono 500 |
| | `numerals` | 34/36, mono 600, −0.01em |
| | `countdown` | 48/48, mono 700, −0.02em |
| | `label` | 12/16, 600, +0.01em |
| | `caption` | 12/16, 400 |
| Space | `space-2…64` | 2, 4, 6, 8, 12, 16, 20, 24, 32, 40, 48, 64 px |
| Radius | `r-2` | 2 px |
| | `r-4` | 4 px |
| | `r-6` | 6 px |
| | `r-8` | 8 px |
| | `r-16` | 16 px (widget/popover only) |
| | `r-full` | 999 px |
| Elevation | `e-0` | none |
| | `e-1` | `0 1px 2px rgba(19,30,28,.08), 0 8px 24px rgba(19,30,28,.10)` |
| Motion | `dur-0` | 0 ms |
| | `dur-1` | 120 ms `cubic-bezier(.05,.7,.1,1)` |
| | `dur-2` | 180 ms `cubic-bezier(.05,.7,.1,1)` |
| | `dur-3` | 260 ms `cubic-bezier(.3,0,.8,.15)` |
| | `dur-tick` | 1000 ms linear |
| | `dur-snap` | 400 ms linear |
| | `dur-spin` | 900 ms linear infinite |
| Layout | `topbar-h` | 56 px |
| | `rail-conversations` | 280 px |
| | `rail-context` | 300 px |
| | `rail-agents` | 380 px |
| | `row-compact` | 32 px |
| | `row-standard` | 44 px |
| | `row-touch` | 56 px |
| | `banner-h` | 32 px |
| | `queue-tile-h` | 96 px |
| | `measure-ops` | 62ch |
| | `measure-widget` | 38ch |
| | `widget-w` | 380 px |
| | `widget-h` | 620 px (max `100dvh − 48px`) |
| | `wait-bar-h` | 3 px |
