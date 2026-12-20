---
name: pansari-room-db
description: >-
  Extends Pansari Wala Room KMP schema, DAOs, and ShopRepository.
  Use when adding entities, migrations, or inventory/order persistence.
---

# Room DB workflow

## Read first
1. `shared/src/nonWebMain/.../data/db/ShopDatabase.kt`
2. Relevant entity + DAO only
3. `RoomShopRepository.kt` mapping methods you will touch

## Rules
- Keep `ShopRepository` API stable; prefer additive methods.
- Do not seed local users or catalog; `ensureSeeded` stays a no-op.
- Do not put Room deps in js/wasm source sets.
- After entity change: Android assemble + iOS shared compile.

## Verify
`./gradlew :androidApp:assembleDebug :shared:compileKotlinIosSimulatorArm64`
