# TransTrack (100% Open-Source) — Module-Wise User Stories & Build Roadmap

This folder contains **77 developer-ready User Stories** across all **25 Backend Modules (`M01`–`M25`)**, aligned 100% with:
- [HLD.md](../HLD.md) & [LLD.md](../LLD.md)
- Workflow Diagrams: [hld_architecture.mmd](../diagrams/hld_architecture.mmd), [hld_workflow.mmd](../diagrams/hld_workflow.mmd), [lld_erd.mmd](../diagrams/lld_erd.mmd), [lld_sequence.mmd](../diagrams/lld_sequence.mmd), [lld_state_workflow.mmd](../diagrams/lld_state_workflow.mmd)

---

## Story Files Index

| File | Modules Covered | Story Count | Focus |
|---|---|---|---|
| [01_Core_Onboarding_and_Fleet_Stories.md](./01_Core_Onboarding_and_Fleet_Stories.md) | `M01`–`M05` | 20 | Phone OTP, multi-role `user_roles`, KYC gates, Owner vs. Driver (`vehicle_driver_links`), Master Data |
| [02_Marketplace_Trips_and_Tracking_Stories.md](./02_Marketplace_Trips_and_Tracking_Stories.md) | `M06`–`M13` | 28 | FTL/PTL Listings, LoadBoard, Requests & 30-min Hold, Atomic Accept, Trips/OTP/POD, Return-Load, Live GPS (`POST /pings` + STOMP), Incidents, Notifications |
| [03_Financials_B2B_Admin_and_Reports_Stories.md](./03_Financials_B2B_Admin_and_Reports_Stories.md) | `M14`–`M25` | 29 | Escrow/Payouts, Cancellations, Claims, LR/POD PDFs, Pricing, Trust, Expenses, B2B Portal, Monetization, Ratings, Admin Control Tower, Reports |

---

## Recommended Sprint Build Order

0. **Sprint 0 — Database Tables & Rollback Setup (Prerequisite):** [docs/db/README.md](../db/README.md)
   - *Goal:* Run versioned SQL migrations (`V001`–`V004`) to create PostgreSQL + PostGIS + TimescaleDB tables, and verify rollback scripts (`R001`–`R004`) work cleanly before Sprint 1 coding begins.
1. **Sprint 1 — Foundation & Fleet (`P0`):** `M01-Identity`, `M02-Profile`, `M03-KYC`, `M04-Fleet`, `M05-MasterData`
   - *Goal:* Users can log in via OTP, Owners pass KYC, register vehicles, and assign Drivers (or self-assign as Owner-Driver).
2. **Sprint 2 — Marketplace & Atomic Booking (`P0`):** `M06-Listing`, `M08-Request`, `M18-Pricing` (estimates), `M13-Notifications`
   - *Goal:* Owners publish `FTL/PTL` listings; Customers search via PostGIS + OSRM and send requests; Owners Accept/Hold/Reject with `SELECT ... FOR UPDATE` + `@Version`.
3. **Sprint 3 — Trip Execution, Live GPS & Next Pickup (`P0`):** `M10-Trip`, `M11-Tracking`, `M09-ReturnLoad`, `M17-Documents` (POD/LR)
   - *Goal:* Driver Mobile App starts trip with Pickup OTP, streams GPS pings via REST -> Redis/Kafka/TimescaleDB -> STOMP live map, completes delivery with Delivery OTP + POD, and triggers `AVAILABLE_FOR_RETURN_LOAD` -> `RETURN_LOAD` listing.
4. **Sprint 4 — Financials, B2B & Operations (`P1`/`P2`):** `M07-LoadBoard`, `M12-Incidents`, `M14-Payments`, `M15-Cancellation`, `M16-Claims`, `M19-Trust`, `M20-Expenses`, `M21-Business`, `M22-Monetization`, `M23-Ratings`, `M24-Admin`, `M25-Reports`.
