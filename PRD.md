# Product Requirements Document (PRD): Pebbly — Guilt-Free Companion To-Do App

**Document Status:** v2.3 (Finalized Android-First Spec)  
**App Name:** Pebbly  
**Target Platform:** Android 12+ (API 31+, Android-first)  
**Tech Stack:** Native Kotlin, Jetpack Compose, Jetpack Glance, Rive Android (Layered Animations), Room, WorkManager, AlarmManager, ML Kit On-Device OCR, Google Play Billing  
**Design Language:** Soft Cozy Illustrated UI (Warm Daylight + Twilight Wind-Down Modes — Non-Punitive & Tactile)  
**Privacy & Sync Model:** Local-First On-Device Core (Room + JSON Backup), Optional Play Billing Entitlement Sync  

---

## 1. Executive Summary & Vision

Traditional task managers (Todoist, Notion) feel cold, rigid, and punishing when life gets busy, while streak-heavy habit trackers trigger guilt spirals after a single missed day. **Pebbly** is a **guilt-free, context-aware Android daily to-do list** where every completed task feeds, energizes, and evolves a pocket-sized virtual companion—helping users build daily momentum gently.

### Core Design Philosophy: *Progress Pauses, Never Punishes*
- **Zero Guilt Loops:** Missed days or skipped tasks never hurt, starve, deduct currency from, or reset your pet. When you step away, your companion simply naps peacefully until you return.
- **Context Over Clutter:** Tasks dynamically surface based on your **current Energy State** (`Low`, `Medium`, `Deep Focus`), **deadlines**, **time of day**, and **live local weather** (which also shifts the weather inside your pet's habitat).
- **Effort-Balanced Rewards:** Completing Quick Wins, Standard Tasks, and Boss Tasks fills your pet's daily **Adventure Energy** to 100%, sending it on a 2-hour real-time expedition while earning **Pebbles** (and **Evolution Sparks**) to customize its cozy nest.

---

## 2. Target Audience & Core Problem

### Primary Audience
- **Students, young professionals, and creatives (ages 18–34)** who find conventional productivity tools sterile, rigid, or overwhelming.

### Secondary Audience
- **Users with ADHD, burnout, or executive dysfunction** who struggle with self-directed motivation and time blindness, and respond strongly to gentle externalized caregiving cues, micro-step breakdowns, and visual timers.

### Pain Points Addressed
1. **Streak Anxiety & Shame:** Broken streaks and point penalties cause users to abandon productivity apps entirely.
2. **Decision Paralysis & Energy Mismatch:** Seeing 30 unranked tasks at once—or tackling deep work while exhausted—stalls momentum.
3. **Procrastination on Heavy Tasks:** Oversized tasks sit untouched for days without support to shrink them.
4. **Time Blindness Before Deadlines:** Passive checklists fail to gently interrupt users right before a scheduled task starts.
5. **Manual Routine Setup:** Re-typing timetables or routine PDFs/screenshots line by line creates friction.

---

## 3. Core User Loop (The Daily Habit Engine)

The app replaces stressful streaks and health bars with a calming **Morning-to-Night Energy Loop**:

1. **Morning Wake-Up:**
   - Opening the app or glancing at the home-screen widget shows your pet waking up in its cozy nest at **0% Adventure Energy**, greeting you with a gentle daily micro-prompt and asking what's on the agenda today.
2. **Task Logging & Effort Tiers (Balanced Rewards):**
   - Users add tasks (via Quick-Add, Voice, Share Sheet, or PDF/Photo Schedule Import) and tap a quick **Effort Tier**:
     - **Quick Win (5–15 min)** *(e.g., Drink water, reply to email)* → Drops a **Berry** (**+15% Energy** + **2 Pebbles**, capped at **4/day** to prevent micro-task farming).
     - **Standard Task (30–60 min)** *(e.g., Workout, pay bills, study 1 hr)* → Drops a **Warm Meal** (**+35% Energy** + **5 Pebbles**).
     - **Boss Task (Deep Work)** *(e.g., Finish presentation, clean apartment)* → Drops a **Golden Treat + Evolution Spark** (**+60% Energy** + **10 Pebbles**, capped at **2/day**).
   - *(Note on Uncheck/Undo: Unchecking a completed task cleanly reverses its granted Energy & Pebbles; skipping or deferring a task carries **zero penalty**.)*
3. **The 100% Threshold (Daily Adventure):**
   - Reaching **100% Energy** sends your companion on a **2-hour real-time automated expedition** (`adventureEndsAt` timestamp + `WorkManager` / `AlarmManager` completion notification).
   - Upon return, the pet brings back a **Postcard**, **Lore Entry**, or **Habitat Decor Item**.
4. **Night Wind-Down:**
   - At the user's chosen bedtime, the UI transitions smoothly into a cozy **Twilight Wind-Down** palette. The pet curls up to sleep and summarizes **today's completed wins and Pebbles earned**—explicitly **never mentioning unfinished tasks**.

---

## 4. Screen-by-Screen App Architecture (MVP)

### 4.1 Screen 1: Onboarding (60 Seconds)
Immediate emotional hook before any optional permissions or Pro upsell:
1. Choose **1 of 3 starter eggs/pets**: **Cozy Capybara**, **Curious Fox**, or **Tiny Sprout**.
2. Name your companion.
3. Log **one easy Quick Win task** (e.g., *"Drink a glass of water"*) and check it off immediately to watch your pet eat its first Berry and gain +15% Energy.

### 4.2 Screen 2: Home — Split-Screen Hub (Default Landing Screen)
Zero tab-hunting—daily companion care and smart task execution live together:
- **Top 40% — Interactive Pet Habitat:**
  - Live animated companion (idle, eating treats, napping, packing for adventure, sleeping at night) using **layered Rive animations** so hats, accessories, and decor render cleanly on any pet.
  - **Real-Time Habitat Weather Window:** Reflects local weather from **Open-Meteo** (sunbeams, gentle rain, clouds, starry night).
  - **Pet Dialogue Bubble:** Displays morning greetings, cached daily **ZenQuotes / Advice Slip** focus tips, encouragement, and **Compassionate Snooze Check-Ins**.
  - **Circular Adventure Energy Meter (`0% → 100%`)** + **Pebble Balance Pill** (`Pebbles` & `Sparks` earned for the Nest Shop).
- **Bottom 60% — Dynamic Smart To-Do Workspace:**
  - **Collapsible Planner Calendar (Week Strip + Monthly Expand):** Compact 7-day week strip pinned cleanly at the top of the task pane (expandable to a full Monthly Calendar sheet/view) showing dot indicators for days with scheduled tasks or recurring routines, letting users tap any upcoming date to plan ahead without breaking the 40/60 split-screen flow.
  - **Energy State Filter Pills (`Low`, `Medium`, `Deep Focus`):** Dynamically re-ranks tasks for the selected date to match your current mental bandwidth using the on-device `FocusScoringEngine`.
  - **Clean Swipeable Task List:** Shows top priority & context-matched tasks with Effort Tier badges (`Berry`, `Meal`, `Golden Treat`), optional scheduled time / weather fit tags (`Outdoor`), and 1-tap completion.
  - **Quick-Add Bar + Import Shortcut:** Inline task entry, Voice mic button, and quick access to the **Backlog / All Tasks** drawer & **PDF/Photo Schedule Importer**.

### 4.3 Screen 3: Adventure & Journal
Positive reinforcement and collection archive:
- **Postcard Gallery:** Illustrated postcards & short cozy lore entries brought back from 2-hour daily adventures.
- **Evolution & Trait Log:** Tracks unlocked personality traits and accessories shaped by the user's real task categories.
- **Non-Punitive Activity Calendar:** Highlights active days with warm stamps/stickers; blank days remain neutral with **zero broken-streak warnings**.

### 4.4 Screen 4: Nest / Habitat Shop
Long-term progression sink for earned **Pebbles** (and **Evolution Sparks**):
- Spend **Pebbles** on cozy room decor: potted plants, rugs, bookshelves, fairy lights, seasonal window themes, and companion hats/accessories.
- Includes live preview inside the pet's habitat before equipping.

### 4.5 Secondary Screens, Sheets & System Surfaces
- **Backlog & Recurring Routines Screen:** Full searchable/filterable view of unscheduled tasks, active recurring routines, and completed history.
- **Schedule & Routine Importer Sheet (PDF / Photo):** Upload or snap a timetable/routine and convert it 100% on-device into daily tasks or recurring routines.
- **Task Editor & Compassionate Snooze Split Sheet:** Edit effort tier, category, due time/alerts, or break a 3+ day task into two smaller Quick Wins.
- **Quick-Capture Overlay / Activity:** Lightweight modal triggered via App Shortcut, Quick Settings Tile, Voice input, or Android Share Sheet.
- **1-Minute Floating Countdown Bubble:** `TYPE_APPLICATION_OVERLAY` companion countdown pill floating over all apps 60 seconds before a timed task.
- **Interactive Home-Screen Widget (Jetpack Glance):** Shows live pet mood, Adventure Energy %, and top 2 priority tasks with 1-tap completion.
- **Settings & Pro Screen:**
  - **Alert Settings:**
    - Toggle **Pre-Due Task Alerts** (default **15 min** prior; customizable `5 / 10 / 15 / 30 min` lead time).
    - Toggle **1-Minute Floating Countdown Bubble** (`60 sec` prior, over all apps) + live `"Display over other apps"` permission badge.
    - Toggle **2-Hour Adventure Return** notification and optional **Morning Wake-Up / Bedtime Wind-Down** nudges.
    - **Delivery Controls:** Sound + Gentle Vibration / Vibrate Only / Silent, plus **Respect Do Not Disturb (DND)** and one-tap permission links (`Alarms & Reminders`, `Notifications`).
  - Bedtime Wind-Down schedule, Energy/Time-block boundaries.
  - Weather City/Coarse Location setup.
  - Manual **JSON Export / Import** backup (SAF) + **Pebbly Pro** upgrade/restore.

---

## 5. Key Differentiators & Context-Aware Intelligence

### 5.1 Personality-Driven Evolution
Instead of a single linear growth bar, the **categories** of tasks a user completes shape how their companion evolves and which traits/gear it unlocks:
- **Health & Movement tasks** → Athletic, outdoorsy traits & gear (bandana, hiking backpack, leaf cape).
- **Work & Study tasks** → Scholarly traits & accessories (tiny round glasses, miniature books, satchel).
- **Rest & Personal tasks** → Cozy, creative traits & accessories (beret & paintbrush, headphones, steaming teacup).

### 5.2 Compassionate Snooze Check-Ins
If a task sits unfinished or deferred for **3+ days**, the pet gently appears in the dialogue bubble:
> *"This one looks heavy. Want me to help break it into two smaller nibbles?"*
- Tapping **Yes** opens a quick 2-subtask split composer (converting one overwhelming Boss/Standard task into two approachable **Quick Wins** that still earn Berries).
- Tapping **Not Today** defers it kindly with zero penalty.

### 5.3 Context-Aware Smart Ranking Engine (`FocusScoringEngine`)
Keeps the bottom 60% task list focused and calm instead of overwhelming:
- **Energy Match (`+40`):** Tasks matching the selected `Low` / `Medium` / `Deep Focus` pill rise to the top.
- **Deadline Urgency (`+40` to `+60`):** Upcoming due times always stay visible.
- **Time-of-Day / Routine Slot (`+20` to `+30`):** Morning, Afternoon, and Evening tasks surface in their natural window.
- **Weather Fit (`+25` / `-50` via Open-Meteo):** `Outdoor` tasks are boosted during clear weather and softly tucked aside with a `"Rainy outside"` note during storms/rain.
- **100% Non-Punitive Deferral:** Deferring or skipping a task simply moves it out of today's active queue—never deducting Energy, Pebbles, or Sparks.

### 5.4 Due Alerts & 1-Minute Floating Countdown Bubble
- **15-Minute Pre-Due Alert (`T - 15 min`, configurable in Alert Settings):** Exact `AlarmManager` notification (`WorkManager` fallback) reminding you gently with **Complete (Feed Pet)** and **Snooze** actions (can also be toggled per task in the Task Editor).
- **1-Minute Floating Countdown Bubble (`T - 60 sec`):** Lightweight foreground service (`WindowManager` + `TYPE_APPLICATION_OVERLAY`) renders a soft, draggable companion bubble on top of all apps showing your pet's mini face + live **`00:59` → `00:00`** countdown, with 1-tap **Done (Feed Pet)** or **Defer** actions. Falls back cleanly to a gentle heads-up notification if overlay permission is not granted or if disabled in Alert Settings.

### 5.5 Schedule & Routine Ingestion (PDF / Photo — 100% On-Device)
- **Sources:** Gallery Photo (`PickVisualMedia`), Camera (`TakePicture`), PDF (`OpenDocument` for `application/pdf`), or Android Share Sheet.
- **On-Device Pipeline:** Android `PdfRenderer` + **Google ML Kit On-Device Text Recognition** (`com.google.mlkit:text-recognition`, bundled offline model) + pure Kotlin `ScheduleTextParser`.
- **Interactive Preview Sheet:** Auto-suggests `Effort Tier` (`Quick Win` / `Standard` / `Boss`), `Category` (`Health`, `Work/Study`, `Rest`), `Time Block`, and `Outdoor` tags; users confirm **Today Only** or **Recurring Daily/Weekday Routine**.

### 5.6 Quick Capture (< 3 Seconds) & Live Home-Screen Widget (Jetpack Glance)
- **Quick Capture:** In-app quick bar, Voice-to-Text (`RecognizerIntent`), Android App Shortcut, Quick Settings Tile, and Share Sheet receiver (text, image, or PDF).
- **Live Jetpack Glance Widget:** Displays your pet's **live mood/state illustration**, **Adventure Energy %**, and your **top 2 priority tasks** with **1-tap completion** directly from the Android home screen (automatically feeding the pet and updating the Energy Meter).

### 5.7 Free Public API Integrations (Keyless & Cached)
- **Open-Meteo (`api.open-meteo.com` & `geocoding-api.open-meteo.com`):** Cached every 3 hours via `WorkManager`; powers both `Outdoor` task scoring and the **live weather window inside the pet's habitat**.
- **ZenQuotes (`zenquotes.io/api/today`) + Advice Slip (`api.adviceslip.com/advice`) + Local Curated Prompts:** Cached once daily so your pet greets you with a gentle, encouraging focus tip even offline.

---

## 6. Visual & UX Direction (Soft Cozy Illustrated Aesthetic)

A warm, inviting, storybook-cozy UI designed to feel calm and comforting:

### Color & Surface Philosophy
- **Daylight Cozy Palette (Default):**
  - Warm Cream / Oat Canvas (`#FAF6F0`), Soft Linen Cards (`#FFFFFF` / `#F3ECE1`), Warm Espresso Ink (`#2D2622`), Muted Taupe Secondary Text (`#7A6F66`), gentle hairline borders (`#E6DDD0`).
  - **Organic Accent Colors:** Sage Mint (`#6BBF8E`) for Health/Quick Wins, Honey Amber (`#F4A259`) for Energy/Meals, Soft Lavender (`#9B8CE8`) for Rest/Personal, Golden Marigold (`#F6C453`) for Golden Treats & Pebbles, Sky Periwinkle (`#72B4EB`) for Weather/Scholarly traits.
- **Twilight Night Wind-Down Palette (Auto at Bedtime / Dark Mode):**
  - Deep Cocoa Plum (`#1C1821`), Dusk Card Surface (`#27222F`), Warm Moonlight Text (`#F4EFEA`), Soft Starlight Gold (`#F6C453`) — soothing on the eyes at night without harsh neon contrast.
- **Shape, Motion & Haptics:**
  - Soft pill & squircle geometry (`16dp–24dp` rounded corners), gentle spring physics on pet reactions & treat drops, and subtle comforting haptics on task completion.
- **Animation Pipeline:**
  - **Rive Android SDK** (`app.rive:rive-android`) for lightweight vector state-machine pet animations (idle breathing, happy bounce, munching, sleeping) + **slot-based accessory overlays** so hats, glasses, and room decor compose cleanly without asset explosion.

---

## 7. Ethical Monetization Model (100% Core Free)

Core productivity, habit loops, and pet care are **never paywalled**:

| Tier | What's Included |
| :--- | :--- |
| **Free Tier (Forever)** | Full Smart To-Do list, Energy filter, 1 starter pet (Cozy Capybara, Curious Fox, or Tiny Sprout), 3 effort tiers, 2-hour Daily Adventures, core personality evolutions, basic Nest decor (bought with earned Pebbles), PDF/Photo Schedule Importer, 15m/1m alerts, Home-Screen Widget, JSON Backup. |
| **Pro Subscription** *(₹199/mo or \$3.99/mo via Google Play Billing)* | • Unlock additional pet species & **multi-pet habitats**<br>• Unlimited custom task categories & advanced recurring routine schedules<br>• Deep-work focus timer sessions paired with companion study/work animations<br>• Exclusive seasonal habitat themes (Autumn Cabin, Rainy Greenhouse, Starry Rooftop) & rare cosmetic outfits |

---

## 8. Technical Architecture & Non-Functional Requirements

### Stack
- **Platform:** Android 12+ (`minSdk = 31`, `targetSdk = 35`), Kotlin, Jetpack Compose.
- **Persistence:** Room (SQLite) + Jetpack Preferences DataStore + SAF JSON Export/Import.
- **Animations & Media:** Rive Android SDK (`rive-android`) + Compose Canvas/Drawables for habitat layers.
- **Alerts & Overlay:** `AlarmManager`, `NotificationManager`, `WindowManager` (`TYPE_APPLICATION_OVERLAY` foreground service for the 1-min countdown bubble).
- **Document/Image OCR:** Android `PdfRenderer` + Google ML Kit On-Device Text Recognition (`com.google.mlkit:text-recognition`).
- **Networking & Background:** Ktor/Retrofit + Kotlinx Serialization, `WorkManager` (3h weather sync, daily prompt sync, 2h adventure return check, daily routine materialization).
- **Widgets:** Jetpack Glance (`glance-appwidget`).
- **Monetization:** Google Play Billing Library (`billing-ktx`).
- **DI:** Hilt.

### Recommended Module / Package Structure
- `core/designsystem` — Cozy Daylight & Twilight Wind-Down themes, rounded tactile cards, typography
- `core/database` — Room entities (`TaskEntity`, `RoutineTemplateEntity`, `PetStateEntity`, `HabitatItemEntity`, `PostcardEntity`, `PebbleLedgerEntity`), DAOs, JSON backup
- `core/network` — Open-Meteo & ZenQuotes/AdviceSlip API clients
- `domain/habit` — `EnergyRewardCalculator` (3 effort tiers + daily caps + Pebble rewards), `AdventureManager`, `EvolutionEngine`, `SnoozeCheckInDetector`
- `domain/scoring` — `FocusScoringEngine` (energy/deadline/time/weather ranking) & `RoutineMaterializer`
- `domain/scheduleparser` — `ScheduleTextParser` (PDF/photo OCR lines → effort-tagged tasks & routines)
- `feature/onboarding` — 60-sec egg/pet picker, naming, first Quick Win tutorial
- `feature/home` — 40/60 Split-Screen Hub (Rive pet habitat + Energy meter + Pebble pill + Smart task list)
- `feature/journal` — Adventure postcards, lore log, personality evolution traits, non-punitive calendar
- `feature/nest` — Habitat & accessory shop (spend Pebbles/Sparks, live equip preview)
- `feature/routineimport` — Photo/Camera/PDF picker, `PdfRenderer` + ML Kit OCR, Review & Confirm sheet
- `feature/alerts` — `AlarmScheduler`, 15m notification actions, `CountdownOverlayService` (1-min floating bubble)
- `feature/quickcapture` — Quick bar, Voice, App Shortcut, Quick Settings Tile, Share receiver
- `feature/widget` — Glance widget (live pet mood + top 2 tasks + 1-tap complete)
- `feature/pro` — Google Play Billing entitlement manager & Pro showcase

### Non-Functional Targets
- **Cold Start:** < 500 ms from Room cache.
- **Zero-Punishment Integrity:** Unit-tested state transitions verifying missed days or skipped tasks never reduce pet energy below 0, never deduct Pebbles, never delete progress, and never break calendar aesthetics.
- **Accessibility:** `>= 48dp` touch targets, `>= 4.5:1` / `7:1` contrast in both Daylight and Twilight palettes, full TalkBack descriptions on pet states & habitat items.

---

## 9. Next Step: Ready to Scaffold

[PRD.md](PRD.md) is finalized (`v2.3`) for **Pebbly**. Next step: initialize the Android Gradle project (`Kotlin + Jetpack Compose + Glance + Room + ML Kit + Rive + Play Billing`) in `c:\Users\VI\Pebbly`.
