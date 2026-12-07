# Vehicle Transportation & Goods Tracking Platform: Requirements Specification

| Item | Detail |
|------|--------|
| Document | Product Requirements Specification (PRS) |
| Product (working name) | **TransTrack**, a goods transportation & live tracking platform |
| Deliverables | Web Application + Mobile Apps (Android & iOS) |
| Version | 1.4 (Draft): adds the two core purposes (v1.1), the Accept / Reject / Will Be Back Soon owner response (v1.2), and cancellation policy, escrow, trust & safety, smart pricing, breakdown handling, transport documents, claims, expenses, business features, revenue model, screens & journeys, legal, risks and QA strategy (v1.3), and the Mobile App vs Web vs Common feature split in §6.1–§6.6 (v1.4) |
| Date | 07-Dec-2026 |
| Status | For review |

---

## 1. Original Requirement (as provided)

> I want to build a Web Application and App for Transport.
> - I want to create a platform for a vehicle transportation system.
> - It should be easy to track where the vehicle is.
> - Dropping the goods and picking up the goods.
> - The app should be available to goods owners so they can track where the vehicle is.
>
> **Additional requirement (v1.1):**
> The web application has two purposes:
> 1. A platform where all vehicle owners register and add their list of vehicles that are ready for transport, along with the type of material, the quantity of material and the price details.
> 2. When a vehicle reaches its destination, it should be ready for another pickup, from that destination location to a customer's location. The vehicle owner decides whether to take that pickup or not.

## 2. Improved Problem Statement

Goods owners (shippers) find it hard to book a reliable vehicle. Once their goods are dispatched, they often can't see where the goods are. Transporters and drivers depend on phone calls to share pickup, location and delivery updates. This leads to delays, disputes and lost goods.

**TransTrack** is a digital platform that connects **Goods Owners**, **Transporters / Fleet Owners** and **Drivers**. It lets them:
1. Book a vehicle for a shipment.
2. Manage **pickup** and **drop (delivery)** of goods with digital proof.
3. **Track the vehicle live** on a map from pickup to delivery.
4. Get automatic notifications at every stage of the shipment.
5. Pay, invoice and resolve issues in one place.

### 2.1 The Two Core Purposes of the Platform

The platform is a **marketplace**. Vehicle owners offer their vehicles, goods owners find and book them, and vehicle owners always decide which loads they take.

#### Purpose 1: Vehicle Availability Listing ("Vehicle Ready for Transport")
- **Vehicle owners** register on the platform and add their **vehicles**.
- For every vehicle that is **ready for transport**, the owner publishes a **listing** that shows:
  - Vehicle details: type, number, capacity, body type
  - **Type of material** it can carry (e.g., cement, grains, steel, FMCG, furniture, electronics, liquids, perishables)
  - **Quantity of material** it can carry (in tons, kg, cubic feet or number of packages; full load or part load)
  - **Price details**: per trip, per ton, per km or per package; fixed or negotiable
  - **Available location** (current city/area), **available date & time**, and preferred destination(s) or routes
- **Goods owners** search and filter the listings, then send a **booking request**.
- The **vehicle owner accepts or rejects** each request.

#### Purpose 2: Return Load / Next Pickup from the Destination ("Backhaul")
- When a vehicle **reaches its destination** and delivers the goods, it would normally drive back **empty**.
- The platform asks the vehicle owner: *"Your vehicle is free at <Destination>. Make it available for the next pickup?"*
- If the owner says yes, the vehicle is **automatically re-listed** as **available at the destination location**. The owner can edit the material type, quantity, price and the direction they want to go next.
- **Customers near the destination** can see this vehicle and send a pickup request (from the destination area to the customer's drop location).
- The platform also **matches open loads** (posted by goods owners) near the destination and sends them to the vehicle owner.
- The **vehicle owner decides** to **accept or reject** each pickup request. Nothing is assigned without the owner's consent.
- Result: fewer empty return trips, more earnings for vehicle owners, and lower prices for customers.

```
 Purpose 1                              Purpose 2
 ──────────                             ──────────
 Owner lists vehicle ─► Goods owner ─► Trip A: Pickup ─► Live tracking ─► Delivered at Destination
   (material, qty,       books            (origin)                              │
    price, location)                                                            ▼
                                                    "Available for next pickup at Destination?"
                                                          │ Yes                       │ No
                                                          ▼                           ▼
                                        Vehicle re-listed at Destination       Vehicle goes offline / returns
                                                          │
                                        Customers' pickup requests / matched loads
                                                          │
                                         Vehicle owner: Accept ✔ / Reject ✖
                                                          │ Accept
                                                          ▼
                                    Trip B: Pickup at Destination ─► Customer's location (tracked)
```

## 3. Goals & Success Metrics

| # | Goal | KPI / Success Metric |
|---|------|----------------------|
| G1 | Real-time visibility of every shipment | ≥ 95% of active trips send a location at least every 30 sec |
| G2 | Easy booking | Shipment booked in ≤ 2 minutes / ≤ 5 screens |
| G3 | Reliable pickup & delivery | ≥ 98% of deliveries have digital Proof of Delivery (POD) |
| G4 | Fewer "where is my goods?" calls | 60% fewer support calls about location |
| G5 | Accurate ETA | ETA within ±15 min of actual for 80% of trips |
| G6 | User satisfaction | App rating ≥ 4.3★, NPS ≥ 40 |
| G7 | More vehicles listed (Purpose 1) | ≥ 70% of registered vehicles have an active listing each week |
| G8 | Fewer empty return trips (Purpose 2) | ≥ 40% of completed trips get a return load accepted within 24 h |
| G9 | Fast owner response | Vehicle owners respond to ≥ 90% of booking/pickup requests within 15 min |

## 4. User Roles (Stakeholders)

| Role | Description | Main Platform |
|------|-------------|---------------|
| **Goods Owner / Shipper** | Person or business that sends goods; books trips and tracks them | Customer Mobile App + Web Portal |
| **Consignee / Receiver** | Person who receives the goods at the drop location | Tracking link (web, no login) + optional app |
| **Vehicle Owner / Transporter / Fleet Owner** | Registers vehicles; **lists vehicles ready for transport** (material type, quantity, price); **accepts, rejects or puts on hold ("Will Be Back Soon", decide within 30 min)** booking and return-load pickup requests; assigns drivers | Vehicle Owner Web Portal + App |
| **Driver** | Drives the vehicle; does pickup & drop; shares live location | Driver Mobile App |
| **Platform Admin** | Manages users, vehicles, pricing, disputes and reports | Admin Web Portal |
| **Support Agent** | Handles tickets, calls and escalations | Admin Web Portal (limited role) |

## 5. Scope

### 5.1 In Scope (MVP + later phases)
- Web application (responsive) for Goods Owners, Transporters and Admin.
- Android & iOS apps: **Customer App** and **Driver App**.
- Shipment booking, vehicle assignment, pickup, live tracking, drop/delivery and POD.
- Notifications (push, SMS, email, WhatsApp optional).
- Payments, invoices and ratings.
- Reports & analytics dashboard.

### 5.2 Out of Scope (for v1)
- Warehouse management (WMS).
- Cross-border customs clearance.
- Fully autonomous route optimization for multi-depot fleets (planned for a later phase).
- Hardware GPS device manufacturing (third-party devices can be integrated).

## 6. Platform & Applications

| App | Users | Platforms |
|-----|-------|-----------|
| Customer App | Goods Owner | Android, iOS |
| Customer Web Portal | Goods Owner (individual & business) | Web (desktop + mobile browser) |
| Driver App | Driver | Android (primary), iOS |
| Vehicle Owner App + Vehicle Owner Web Portal | Vehicle Owner / Fleet Owner | Android, iOS + Web |
| Admin Portal | Admin, Support | Web |
| Public Tracking Page | Consignee / anyone with the link | Web (no login, secure link) |

### 6.1 How We Decide: Mobile App vs Web Application

| Put it in the **Mobile App** when the feature… | Put it in the **Web Application** when the feature… | Put it in **Both** when the feature… |
|---|---|---|
| Needs **GPS / background location** (live tracking, geofence) | Needs a **big screen** (control tower, large tables, many vehicles on a map) | Is a **core marketplace action** that users do anywhere (list, search, book, Accept/Reject) |
| Needs the **camera** (goods photos, POD, documents, receipts, selfie) | Involves **heavy data entry or bulk work** (Excel upload, bulk listing, configuration) | Is **viewing information** (tracking, trip status, invoices, POD) |
| Needs **signature capture / touch input** on site | Is **admin, configuration or moderation** work | Is **money** the user must see (payments, escrow, earnings, refunds) |
| Must work **offline / on a poor network** on the road | Is **detailed reports, analytics and exports** | Is **account & trust** (login, profile, KYC upload, ratings, support, legal) |
| Needs **instant push with action buttons** (one-tap Accept / Reject / Will Be Back Soon) | Is an **integration** setup (API keys, webhooks, ERP, accounting) | |
| Is used **while driving or at pickup/drop** (driver flows, SOS, incidents) | Must be opened **without installing an app** (public tracking link) | |

### 6.2 Channel per User Role

| Role | Mobile App | Web Application | Primary Channel |
|------|-----------|-----------------|-----------------|
| **Driver** | ✅ Driver App (all driver work) | ❌ Not needed | **App only** |
| **Vehicle Owner (1–5 vehicles)** | ✅ Owner App (listings, requests, tracking, earnings) | ✅ Optional | **App first** |
| **Fleet Owner (many vehicles)** | ✅ Owner App (on the move) | ✅ Owner Web Portal (fleet, bulk, reports) | **Both** |
| **Goods Owner (individual / small business)** | ✅ Customer App | ✅ Customer Web Portal | **App first** |
| **Business / Corporate Customer** | ✅ Customer App (track, approve) | ✅ Customer Web Portal (bookings, users, billing, API) | **Web first** |
| **Consignee / Receiver** | ❌ Not needed | ✅ Public tracking page (link via SMS/WhatsApp) | **Web link only** |
| **Admin / Support / Finance** | ⚠️ Optional: read-only dashboard + alerts (Phase 3) | ✅ Admin Portal (everything) | **Web only** |

### 6.3 📱 Functionalities in the Mobile App Only

| # | Functionality | App | Why App only | Ref |
|---|---------------|-----|--------------|-----|
| A1 | Share **live GPS location in the background** during a trip (adaptive frequency, battery-optimized) | Driver | Needs phone GPS + background service | FR-43, FR-44, NFR-06 |
| A2 | **Offline buffering** of GPS points, status updates and POD; auto-sync when back online | Driver | Works on the road with poor network | FR-49, NFR-07 |
| A3 | **Turn-by-turn navigation** to pickup and drop | Driver | Used while driving | FR-37 |
| A4 | **Arrived at Pickup / Arrived at Drop** with geofence validation | Driver | Needs the device's real location | FR-38, FR-56 |
| A5 | **Enter pickup OTP** + capture **goods photos, item count, loading confirmation** | Driver | Camera + done at the pickup point | FR-39, FR-40 |
| A6 | Capture the **weighbridge slip** photo | Driver | Camera at the weighbridge | FR-188 |
| A7 | **Delivery OTP + POD**: signature on screen, photos, receiver name, remarks (damaged/short) | Driver | Touch signature + camera at the drop point | FR-57, FR-58, FR-193 |
| A8 | **Incident reporting** (breakdown, accident, puncture, theft…) with photos + location | Driver | Happens on the road | FR-178 |
| A9 | **SOS / emergency button** | Driver | Needs one-tap access + live location | FR-67, FR-180 |
| A10 | **Goods handover during transshipment** (OTP + photos) | Driver | Done on the road between two vehicles | FR-181 |
| A11 | **Driver selfie check** before starting a trip | Driver | Front camera + face match | FR-169 |
| A12 | **Driver document wallet**: show RC, licence, LR and e-way bill at checkpoints | Driver | Shown on the phone to police/RTO | FR-191 |
| A13 | **Expense entry with receipt photo** (fuel, toll, labour) and settling driver advances | Driver, Owner | Camera + done on the spot | FR-201, FR-203 |
| A14 | **Mock-location / fake-GPS detection** | Driver | Device-level check | FR-165 |
| A15 | **Actionable push notifications**: **Accept / Reject / Will Be Back Soon** straight from the notification | Owner | Instant response increases acceptance | FR-132, FR-135 |
| A16 | **Return-Load prompt** right after delivery ("Available for next pickup at <Destination>?") | Owner, Driver | Must appear instantly at the destination | FR-114 |
| A17 | **Hold-countdown reminders** (15 min / 5 min left) as push alerts | Owner | Time-critical alert | FR-139 |
| A18 | **Show pickup OTP / QR** to the driver at handover | Customer | Done face-to-face at the pickup point | FR-39 |
| A19 | **Masked calling** (tap to call driver/owner/customer) | All app users | Phone dialler | FR-65 |
| A20 | **Biometric login** (fingerprint / face) and stay-logged-in | All app users | Device feature | FR-01 |
| A21 | **Voice prompts & large-button driver UI** in regional languages | Driver | Low-literacy and hands-busy use | NFR-08 |
| A22 | Driver **"On Duty / Off Duty"** switch (controls location tracking) | Driver | Location consent on the device | LC-01 |

### 6.4 🖥️ Functionalities in the Web Application Only

| # | Functionality | Portal | Why Web only | Ref |
|---|---------------|--------|--------------|-----|
| W1 | **Admin dashboard & control tower**: live map of all trips + alert panel | Admin | Big screen, many vehicles at once | FR-79, FR-82 |
| W2 | **User, owner, driver and vehicle management**: approve, warn, suspend, block | Admin | Back-office work | FR-80, FR-168 |
| W3 | **KYC review & listing moderation queue** | Admin | Document review on a large screen | FR-08, FR-166 |
| W4 | **Configuration**: pricing rules, commission, cancellation policy, hold duration, reminder times, vehicle types, material list, cities, restricted goods | Admin | Admin-only settings | FR-28, FR-81, FR-143, FR-150, FR-176, FR-216 |
| W5 | **Subscription plans & featured-listing setup** | Admin | Business configuration | FR-217, FR-218 |
| W6 | **Fraud alerts & investigation** | Admin | Analysis work | FR-165 |
| W7 | **Claims & disputes decision**, escrow freeze/release override, cancellation waiver | Admin | Finance/back-office decisions with evidence | FR-152, FR-195, FR-197 |
| W8 | **Payout processing & payment reconciliation** | Admin (Finance) | Finance operations | FR-71 |
| W9 | **Roles & permissions, audit log** | Admin | Security administration | FR-84, FR-85 |
| W10 | **Content management**: FAQ, T&C, privacy policy versions, grievance officer details | Admin | CMS work | LC-03, LC-11 |
| W11 | **Manual assign / re-offer trips**, transshipment arranged by admin | Admin | Operations desk | FR-83, FR-181 |
| W12 | **Company users & roles** (Admin, Booker, Approver, Finance, Viewer) | Business Customer | Company setup | FR-208 |
| W13 | **Approval-workflow rules & contract rates per route** | Business Customer | Configuration | FR-209, FR-210 |
| W14 | **Bulk booking via Excel upload** | Business Customer | File upload + data entry | FR-212 |
| W15 | **API keys, webhooks, ERP integration setup** | Business Customer | Developer/IT setup | FR-213 |
| W16 | **Monthly credit billing**, consolidated invoices, cost-centre reports | Business Customer | Finance work | FR-211, FR-214 |
| W17 | **Bulk vehicle listing** and **bulk vehicle/driver upload** | Fleet Owner | Many vehicles at once | FR-102 |
| W18 | **Advanced reports & analytics** (multi-filter, charts, lane-wise costs, fuel efficiency, profit per vehicle) + **Excel/PDF/Tally export** + scheduled email reports | Owner, Customer, Admin | Large tables & exports | FR-86 – FR-89, FR-204, FR-205, FR-207, FR-215 |
| W19 | **Public tracking page** for the consignee (no login, link expires after delivery) | Consignee | Opens from an SMS/WhatsApp link without installing an app | FR-47 |
| W20 | **Trip document pack download** (LR + e-way bill + invoice + POD as one PDF) for many trips at once | Owner, Customer | Bulk download & printing | FR-190 |

### 6.5 🔁 Common Functionalities (Both Mobile App & Web Application)

| # | Functionality | Users | App behaviour | Web behaviour | Ref |
|---|---------------|-------|---------------|---------------|-----|
| C1 | **Registration & login (mobile OTP)**, forgot password, logout from all devices | All | + biometric login | + email login option | FR-01 – FR-06 |
| C2 | **Profile, saved addresses, language selection** | All | Same | Same | FR-04, FR-07 |
| C3 | **KYC & vehicle document upload** | Owner, Driver | Upload with the camera | Upload a file (PDF/JPG) | FR-08, FR-09 |
| C4 | **Document expiry reminders** | Owner | Push | Email + dashboard banner | FR-10 |
| C5 | **Add / edit vehicles and drivers** | Owner | One at a time | One at a time + bulk (W17) | FR-12 – FR-14 |
| C6 | ⭐ **Create / edit / pause a Vehicle Availability Listing** (material, quantity, price, location, date, routes) | Owner | Quick form, map pin by GPS | Full form | FR-90 – FR-104 |
| C7 | ⭐ **Return-Load listing**: edit material, quantity, price, direction before publishing; auto-list setting | Owner | Opened from the prompt (A16) | From "My Listings" | FR-116 – FR-119 |
| C8 | **Search vehicle listings** (list + map), filters, sort | Customer | Same | Same | FR-105 – FR-107 |
| C9 | **Send booking / pickup request**, post a Load Requirement | Customer | Same | Same | FR-108, FR-112, FR-121 |
| C10 | ⭐ **Requests inbox: Accept / Reject / Will Be Back Soon** with the 30-min countdown | Owner | + actionable push (A15) | Inbox page + browser notification | FR-110, FR-124, FR-135 – FR-141 |
| C11 | **Request status** (Requested / On Hold countdown / Accepted / Rejected / Expired), cancel request | Customer | Same | Same | FR-138, FR-140 |
| C12 | **Cancellation with charge preview** and reason | Customer, Owner | Same | Same | FR-145 – FR-147 |
| C13 | **Live tracking** of the vehicle on a map, ETA, trip timeline, route history | Customer, Owner | Single trip / my fleet | Single trip / full fleet map | FR-43 – FR-48, FR-53, FR-54 |
| C14 | **Share tracking link** (SMS / WhatsApp / copy link) | Customer, Owner | Native share sheet | Copy link / send by email | FR-47 |
| C15 | **Alerts**: delay, route deviation, long stop, incident | Customer, Owner | Push | Email + browser notification + dashboard | FR-51, FR-52, FR-179 |
| C16 | **Payments & escrow**: pay the advance, see escrow status, pay the balance, refunds | Customer | UPI intent / cards | Cards / net banking / UPI QR | FR-68 – FR-72, FR-153 – FR-160 |
| C17 | **Earnings, escrow release & payouts view** | Owner | Summary | Detailed statements | FR-71, FR-160 |
| C18 | **Trip documents**: view & download LR, e-way bill, invoice, POD | Customer, Owner | Single trip | Single + bulk (W20) | FR-61, FR-70, FR-186, FR-190 |
| C19 | **Smart price suggestion & demand heatmap** | Owner, Customer | Compact view | Full map | FR-171 – FR-175 |
| C20 | **Ratings & reviews** | Customer, Owner | Same | Same | FR-74, FR-75 |
| C21 | **Raise and track a damage claim / dispute** with evidence | Customer, Owner | Photos from the camera | File upload | FR-76, FR-194 – FR-199 |
| C22 | **Support tickets, FAQ / help centre, in-app chat** | All | Same | Same | FR-76 – FR-78, FR-65 |
| C23 | **Notification centre & preferences** | All | Push + in-app | Email + browser + in-app | FR-63, FR-66 |
| C24 | **Reliability score & verified badges** (own score; badges on listings) | Owner, Customer | Same | Same | FR-161 – FR-164 |
| C25 | **Report a user / listing** | All | Same | Same | FR-167 |
| C26 | **Basic dashboard** (today's requests, active trips, spend/earnings summary) | Owner, Customer | Summary cards | Summary + charts | FR-79, FR-86, FR-87 |
| C27 | **Goods insurance purchase at booking** | Customer | Same | Same | FR-198 |
| C28 | **Subscription purchase, referral & loyalty** | Owner, Customer | Same | Same | FR-217, FR-219, FR-220 |
| C29 | **Booking approval** (approve / reject a booking) | Business Approver | Push + one-tap approve | Approvals page | FR-209 |
| C30 | **Legal**: accept T&C/privacy, consent management, **delete account** | All | Same (required by app stores) | Same | LC-01 – LC-05 |

### 6.6 Summary

```
                 ┌──────────────────────────── COMMON (C1–C30) ────────────────────────────┐
                 │ Login · Profile · KYC upload · Vehicles · ⭐Listings · ⭐Return-load edit  │
                 │ Search · Booking request · ⭐Accept/Reject/Will Be Back Soon · Tracking    │
                 │ Payments & escrow · Documents · Ratings · Claims · Support · Legal         │
 ┌───────────────┴──────────────┐                                ┌─────────────────────────┴──────────────┐
 │  📱 APP ONLY (A1–A22)         │                                │  🖥️ WEB ONLY (W1–W20)                   │
 │  Driver GPS & offline sync   │                                │  Admin portal & control tower          │
 │  Navigation · Geofence       │                                │  Configuration · Moderation · Fraud    │
 │  Pickup/Delivery OTP + POD   │                                │  Claims decision · Payouts · Audit     │
 │  Camera: photos, slips, docs │                                │  Business users · Approvals rules      │
 │  Incident · SOS · Handover   │                                │  Bulk upload · API/ERP · Credit billing│
 │  Actionable push · Return-   │                                │  Advanced reports & exports            │
 │  load prompt · Masked call   │                                │  Public tracking page (consignee)      │
 └──────────────────────────────┘                                └────────────────────────────────────────┘
```

> **Build tip:** use one backend (shared APIs) for every channel. With **Flutter** or **React Native** for the apps and **React/Next.js** for the web, most "Common" screens can share business logic, so each feature is built once and works everywhere.

---

## 7. Functional Requirements

> Priority: **M** = Must have (MVP), **S** = Should have, **C** = Could have (future)
>
> ⭐ The two **core purposes** are in **§7.15 Vehicle Availability Listing** and **§7.16 Return Load / Next Pickup from Destination**. The marketplace safeguards are in §7.17 – §7.26.

### 7.1 User Registration, Login & Profile

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-01 | Users can register with mobile number + OTP. Email/password and Google/Apple sign-in are optional. | M |
| FR-02 | Role-based sign-up: Goods Owner, Transporter, Driver. | M |
| FR-03 | Business accounts can add company name, GST/Tax ID, billing address and multiple users. | S |
| FR-04 | Users can manage their profile: name, photo, addresses, saved locations and contacts. | M |
| FR-05 | Secure logout, session timeout and "logout from all devices". | M |
| FR-06 | Forgot password / re-verify via OTP. | M |
| FR-07 | Multi-language support (e.g., English, Hindi and regional languages). | S |

### 7.2 KYC & Verification

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-08 | Drivers upload a driving licence, an ID proof and a photo, and admin verifies them. | M |
| FR-09 | Transporters upload business documents and vehicle documents (RC, insurance, permit, fitness, PUC). | M |
| FR-10 | Document expiry tracking, with reminders 30/15/7 days before expiry. | S |
| FR-11 | Unverified drivers and vehicles cannot be assigned to trips. | M |

### 7.3 Vehicle & Fleet Management

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-12 | Transporters can add, edit and deactivate vehicles: number, type, capacity (kg / volume), body type (open, closed, container, refrigerated). | M |
| FR-13 | Vehicle categories: Two-wheeler, Mini truck, Pickup, LCV, HCV, Trailer, Container. | M |
| FR-14 | Transporters can add drivers and link them to vehicles. | M |
| FR-15 | Vehicle availability status: Available / Listed / Booked / On Trip / **Available for Return Load** / Under Maintenance / Inactive. See §7.15 and §7.16. | M |
| FR-16 | Maintenance log and service reminders. | C |
| FR-17 | Integration with third-party GPS/telematics devices installed in vehicles. | S |

### 7.4 Shipment Booking (Goods Owner)

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-18 | Goods Owners can create a shipment with: pickup address, drop address(es), pickup date/time, goods type, weight, dimensions, quantity, and special handling (fragile, perishable, hazardous). | M |
| FR-19 | Addresses can be picked on a map (pin drop), by search (autocomplete) or from saved addresses. | M |
| FR-20 | Support for **multiple pickups and multiple drops** in a single trip (multi-stop). | S |
| FR-21 | The system suggests a suitable vehicle type based on goods weight and volume. | M |
| FR-22 | Show an estimated price, distance and travel time before confirmation. | M |
| FR-23 | Booking types: Instant (now), Scheduled (future date) and Recurring (daily/weekly). | M / S / C |
| FR-24 | Upload goods photos, invoice or e-way bill at booking. | S |
| FR-25 | Add consignee (receiver) name and phone for the drop location. | M |
| FR-26 | Cancel or modify a booking before pickup, following the cancellation policy and charges. | M |
| FR-27 | Optional goods insurance at booking. | C |

### 7.5 Pricing & Quotes

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-28 | Admin-configurable pricing: base fare + per km + per kg + waiting charges + toll + loading/unloading. | M |
| FR-29 | Option for transporters to **bid / quote** on a shipment (marketplace mode). | S |
| FR-30 | Coupons, discounts and corporate contract rates. | C |
| FR-31 | Show taxes (GST/VAT) separately on the price breakdown. | M |

### 7.6 Dispatch & Vehicle Assignment

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-32 | **Suggest** the nearest available verified vehicles that match the vehicle type and material. The vehicle is assigned **only after the Vehicle Owner accepts** (see FR-110, FR-124). | M |
| FR-33 | Transporters can manually accept or reject a booking and assign a driver/vehicle. | M |
| FR-34 | Drivers receive a trip request and can accept or reject it within a configurable time (e.g., 60 sec). | M |
| FR-35 | If no one accepts, re-assign automatically and notify admin. | M |
| FR-36 | Goods Owners can see the assigned driver's name, photo, phone (masked call), vehicle number and rating. | M |

### 7.7 Pickup of Goods

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-37 | The driver app gives turn-by-turn navigation to the pickup location. | M |
| FR-38 | The driver marks **"Arrived at Pickup"**. The system checks this with a geofence (e.g., within 200 m). | M |
| FR-39 | The pickup is confirmed with an **OTP/QR code** shared by the Goods Owner. | M |
| FR-40 | The driver captures goods photos, item count and a loading confirmation at pickup. | M |
| FR-41 | Record waiting time at pickup. Charges apply after the free waiting period. | S |
| FR-42 | The driver can report pickup issues: goods not ready, wrong address, goods mismatch or overweight. | M |

### 7.8 Live Vehicle Tracking (Core Feature)

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-43 | Show the vehicle's live location on a map to the Goods Owner, Transporter and Admin. | M |
| FR-44 | The location updates every **10–30 seconds** while on trip. The interval is configurable. | M |
| FR-45 | Show the planned route, the route actually travelled (breadcrumb trail) and the remaining distance. | M |
| FR-46 | Show a **live ETA** that is recalculated based on traffic. | M |
| FR-47 | Share a **secure tracking link** with the consignee or others. No login needed, and the link expires after delivery. | M |
| FR-48 | Show the trip timeline: Booked → Assigned → Arrived at Pickup → Picked Up → In Transit → Arrived at Drop → Delivered. | M |
| FR-49 | **Offline handling**: the driver app stores GPS points when there is no network and uploads them when back online. | M |
| FR-50 | Fallback tracking via a vehicle GPS device or the driver's SIM location if the app is closed. | S |
| FR-51 | **Geofence alerts** on entry to and exit from pickup/drop zones. | M |
| FR-52 | Alerts for **route deviation**, **long stoppage** (e.g., > 30 min), **over-speeding** and **GPS signal lost**. | S |
| FR-53 | The Transporter/Admin sees a **fleet map** of all vehicles with status colours. | M |
| FR-54 | Trip history replay (playback of the route) for completed trips. | S |
| FR-55 | Temperature/humidity tracking for refrigerated vehicles using IoT sensors. | C |

### 7.9 Drop / Delivery of Goods

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-56 | The driver marks **"Arrived at Drop"**. This is checked by geofence. | M |
| FR-57 | Delivery is confirmed with an **OTP given to the consignee**. | M |
| FR-58 | Capture **Proof of Delivery (POD)**: receiver name, signature, photo of delivered goods, timestamp and GPS location. | M |
| FR-59 | Support **partial delivery** and **rejected/returned goods** with a reason. | S |
| FR-60 | Collect Cash on Delivery (COD) or freight-to-pay, if applicable. | S |
| FR-61 | The POD is automatically shared with the Goods Owner by app, email and download (PDF). | M |
| FR-62 | Report delivery issues: receiver not available, address not found, damaged goods. | M |

### 7.10 Notifications & Communication

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-63 | Push, SMS and email notifications on each status change: booked, driver assigned, arrived, picked up, delayed, arriving soon, delivered. | M |
| FR-64 | WhatsApp notifications with the tracking link. | S |
| FR-65 | **Masked calling** and in-app chat between Goods Owner and Driver, so real numbers are not shared. | S |
| FR-66 | Users can set notification preferences. | S |
| FR-67 | SOS / emergency button in the Driver App that alerts admin with the location. | S |

### 7.11 Payments, Invoicing & Settlement

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-68 | Payment methods: UPI, card, net banking, wallet, cash, and credit (for business accounts). | M |
| FR-69 | Payment timing: pay at booking, at delivery, or monthly billing for corporate accounts. | M / S |
| FR-70 | Auto-generate a tax-compliant invoice (PDF) after delivery. | M |
| FR-71 | Transporter/Driver earnings dashboard and payout settlement (weekly/daily). | M |
| FR-72 | Refunds for cancellations as per policy. | M |
| FR-73 | Platform commission is configurable by admin. | M |

### 7.12 Ratings, Feedback & Support

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-74 | Goods Owners rate the driver and service (1–5★ + comments) after delivery. | M |
| FR-75 | Drivers rate the Goods Owner. | S |
| FR-76 | Raise a support ticket or dispute (damage, delay, overcharge, missing goods) with photo attachments. | M |
| FR-77 | Track ticket status and SLA. Escalate to admin if the SLA is breached. | S |
| FR-78 | FAQ / help centre inside the app. | S |

### 7.13 Admin Portal

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-79 | Dashboard: active trips, vehicles online, deliveries today, delays, revenue. | M |
| FR-80 | Manage users, transporters, drivers and vehicles (approve, block, edit). | M |
| FR-81 | Configure pricing, vehicle types, goods categories, cancellation rules and serviceable cities. | M |
| FR-82 | Live **control tower** map of all trips with alert panel. | M |
| FR-83 | Manually assign or re-assign trips. | M |
| FR-84 | Role-based access control (Super Admin, Ops, Finance, Support). | M |
| FR-85 | Audit log of all admin actions. | M |

### 7.14 Reports & Analytics

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-86 | Goods Owners: shipment history, spend report, on-time delivery %. Exportable to Excel/PDF. | M |
| FR-87 | Transporters: trips, earnings, vehicle utilization, driver performance, fuel/distance reports. | S |
| FR-88 | Admin: revenue, commission, cancellations, delays, city-wise demand heatmap. | S |
| FR-89 | Scheduled email reports (daily/weekly). | C |

### 7.15 ⭐ Core Purpose 1: Vehicle Availability Listing (Vehicle Ready for Transport)

**A. Creating a listing (Vehicle Owner)**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-90 | A Vehicle Owner can create a **Vehicle Availability Listing** for any of their verified vehicles that is ready for transport. | M |
| FR-91 | The listing shows **vehicle details** pulled from the vehicle profile: vehicle type, number (partly masked to the public), capacity, body type and photos. | M |
| FR-92 | The owner selects one or more **types of material** the vehicle can carry from an admin-managed list (e.g., Cement, Steel, Grains, FMCG, Furniture, Electronics, Textiles, Liquids/Tanker, Perishables/Cold chain, Hazardous) and can add notes. | M |
| FR-93 | The owner enters the **quantity of material** the vehicle can carry: weight (kg/tons), volume (cubic ft/m³), or number of packages/pallets. | M |
| FR-94 | The owner chooses **Full Truck Load (FTL)** or **Part Truck Load (PTL)**. For PTL, the remaining capacity is tracked and reduced automatically as bookings are accepted. | M / S |
| FR-95 | The owner enters **price details**, using one pricing model: per trip (fixed), per ton, per km or per package. | M |
| FR-96 | The price can be marked **Fixed** or **Negotiable**. For negotiable prices, goods owners can send a counter-offer. | M / S |
| FR-97 | The price can include or exclude loading/unloading, tolls and taxes. This is shown clearly to the goods owner. | M |
| FR-98 | The owner sets the **available-from location** (current city/area, picked on a map), **available date & time**, and an optional **available-until** time. | M |
| FR-99 | The owner can set **preferred destination(s)/routes** (e.g., "Hyderabad → Bengaluru / Chennai") or "Any destination". | M |
| FR-100 | The owner can assign a **driver** to the listing now or later, before pickup. | M |
| FR-101 | The owner can **edit, pause, re-activate or delete** a listing. A listing with an accepted booking cannot be deleted. | M |
| FR-102 | The owner can list **multiple vehicles at once** (bulk listing) from the fleet page. | S |
| FR-103 | Listings **expire automatically** after the available-until time, and the owner is notified to renew. | M |
| FR-104 | Only **KYC-verified owners and vehicles with valid documents** can publish listings (see FR-11). | M |

**B. Finding and booking a listed vehicle (Goods Owner / Customer)**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-105 | Goods Owners can **search listings** by pickup location (radius), destination, date, material type, quantity required, vehicle type, FTL/PTL and price range. | M |
| FR-106 | Results are shown as a **list and a map view**, sortable by price, distance to pickup, rating and available time. | M |
| FR-107 | The listing detail page shows the vehicle, owner rating, materials accepted, capacity, price breakdown and availability. | M |
| FR-108 | The Goods Owner sends a **Booking Request** with pickup address, drop address, material type, quantity, preferred pickup time and an optional counter-offer price. | M |
| FR-109 | The system **blocks requests that don't fit the listing**: material type not accepted, quantity above remaining capacity, or date outside the availability window. | M |
| FR-110 | The **Vehicle Owner responds** to each booking request with one of three options: **Accept**, **Reject** or **Will Be Back Soon**. "Will Be Back Soon" must be followed by Accept or Reject **within 30 minutes**. The full rules are in §7.16 E (FR-135 – FR-144). Counter-offer is optional, depending on §21 Q4. | M |
| FR-111 | On acceptance, a **Shipment/Trip** is created automatically and continues through the normal pickup → tracking → delivery flow (§7.7–§7.9). | M |
| FR-112 | Goods Owners can also **post a Load Requirement** (material, quantity, from, to, date, budget). Matching vehicle owners are notified and can send a quote. | S |
| FR-113 | Goods Owners can save searches and get alerts when a matching vehicle is listed. | C |

### 7.16 ⭐ Core Purpose 2: Return Load / Next Pickup from Destination (Backhaul)

**A. Making the vehicle available at the destination**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-114 | When a trip is marked **Delivered** (POD captured), the system automatically prompts the **Vehicle Owner (and driver)**: *"Your vehicle is free at <Destination>. Make it available for the next pickup?"* | M |
| FR-115 | The owner chooses **Yes, list for return load**, **No, returning empty / going offline**, or **Decide later**. | M |
| FR-116 | If **Yes**, a new **Return Load Listing** is created and pre-filled with: the vehicle, **available location = the delivery (destination) location**, available time = now (editable), **material types, capacity and price copied from the previous listing**. | M |
| FR-117 | Before publishing, the owner can **edit** the material type, quantity, price, preferred direction (e.g., "back towards origin city" or "any"), maximum pickup radius (e.g., 25 km from destination) and how long the vehicle can wait. | M |
| FR-118 | The owner can turn on **"Auto-list for return load"** in settings, so the vehicle is re-listed automatically after every delivery. The owner still approves every pickup request. | S |
| FR-119 | Owners can **pre-announce** a return load before delivery, e.g., "Arriving at Chennai at 6 PM, available for loads to Hyderabad". The listing becomes visible when the trip's ETA is within a set time (e.g., 6 h). | S |

**B. Customers finding the vehicle and sending pickup requests**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-120 | Customers near the destination see the vehicle in search results as **"Return Load – Available Now / Arriving Soon"** with a distinct badge. | M |
| FR-121 | A customer sends a **Pickup Request**: pickup address (near the destination), the customer's drop location, material, quantity, time and an optional offered price. | M |
| FR-122 | The system **auto-matches** open Load Requirements (FR-112) and new pickup requests to the return-load vehicle, by distance to pickup, direction of travel, material type, capacity and time. It then **suggests the best matches** to the owner. | M |
| FR-123 | Matched loads that go towards the owner's preferred direction or home base are shown with a higher "match score". | S |

**C. Vehicle Owner decision (Accept / Reject)**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-124 | The **Vehicle Owner decides** on every return-load pickup request: **Accept**, **Reject** (with an optional reason) or **Will Be Back Soon** (must decide within 30 min, see §7.16 E). **No pickup is ever assigned without the owner's acceptance.** | M |
| FR-125 | Each request shows the owner: pickup distance from the vehicle's current location, the customer's drop location, total trip distance, material, quantity, offered price, estimated earnings, and the customer's rating. | M |
| FR-126 | The owner can receive **multiple requests** for the same vehicle. Accepting one **auto-declines the others** for FTL; for PTL, it reduces the remaining capacity. | M |
| FR-127 | If the owner doesn't respond within the response window, or doesn't Accept/Reject within 30 min after "Will Be Back Soon", the request **expires**. The customer is notified and shown other vehicles. | M |
| FR-128 | On acceptance, a **new Trip** is created: **Pickup at the destination area → the customer's location**. It follows the full pickup OTP → live tracking → delivery OTP + POD flow. | M |
| FR-129 | If there are no accepted requests before the listing's wait-until time, the listing expires. The owner is notified and can extend it or mark the vehicle as returning empty. | M |
| FR-130 | **Chained trips**: after the return trip is delivered, the same prompt (FR-114) appears again, so the vehicle can keep moving with loads. | M |
| FR-131 | Reports show **return-load utilization**: % of trips with a return load, empty km saved and extra earnings. | S |

**D. Notifications for both purposes**

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-132 | The Vehicle Owner gets an instant push, SMS or WhatsApp notification for every new booking request or pickup request, with one-tap **Accept / Reject / Will Be Back Soon**. | M |
| FR-133 | The Goods Owner/Customer is notified when a request is accepted, rejected, put on hold ("Will Be Back Soon") or expired. | M |
| FR-134 | The Vehicle Owner is reminded to list the vehicle for a return load if they haven't responded to the post-delivery prompt within 30 min. | S |

### 7.16 E. Owner Response Options: Accept / Reject / Will Be Back Soon (applies to Purposes 1 & 2)

| Option | Meaning | Result |
|--------|---------|--------|
| ✅ **Accept** | The owner takes the load | A shipment/trip is created and the customer is notified |
| ❌ **Reject** | The owner does not take the load | The request is closed, the customer is notified and shown other vehicles |
| ⏳ **Will Be Back Soon** | The owner needs time to decide (e.g., checking the driver, route or price) | The request goes **On Hold**. The owner **must Accept or Reject within 30 minutes** |

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-135 | Every booking request (Purpose 1) and return-load pickup request (Purpose 2) shows the owner three buttons: **Accept**, **Reject** and **Will Be Back Soon**. | M |
| FR-136 | When the owner taps **Will Be Back Soon**, the request status changes to **On Hold** and a **30-minute countdown** starts. | M |
| FR-137 | While a request is On Hold, the owner sees only **Accept** and **Reject**. "Will Be Back Soon" can be used **only once per request** and **cannot be extended**. | M |
| FR-138 | The customer sees *"The vehicle owner will respond within 30 minutes"* with a **live countdown**. During this time, the customer can **cancel the request** or browse other vehicles. | M |
| FR-139 | The owner gets **reminders** at **15 minutes** and **5 minutes** before the hold ends (push, plus SMS/WhatsApp). | M |
| FR-140 | If the owner does **not Accept or Reject within 30 minutes**, the request is **automatically Expired**. It is **never auto-accepted**. The customer is notified and shown other matching vehicles. | M |
| FR-141 | While a request is On Hold, the vehicle **stays listed** and can receive other requests. If the owner accepts another request that uses the full capacity (FTL), all requests on hold for that vehicle are **auto-declined**, and those customers are notified. | M |
| FR-142 | On **Reject**, the owner can pick an optional reason: Price too low, Route not preferred, Material not suitable, Vehicle/driver not available, or Other. | S |
| FR-143 | Admin can configure the hold duration (**default 30 min**) and the reminder times. | S |
| FR-144 | Reports show each owner's **average response time**, the % of requests put on hold, and the % of holds that expired. Owners who often let holds expire can get a lower ranking in search results. | S |

### 7.17 Cancellation & No-Show Policy

**Cancellation rules (all amounts and times are admin-configurable; the values below are suggested defaults)**

| # | Who cancels / what happens | When | Charge / Penalty | Who gets the money |
|---|---------------------------|------|------------------|--------------------|
| CP-1 | Customer cancels | Before the owner accepts (Requested / On Hold) | Free | — |
| CP-2 | Customer cancels | Within 15 min after acceptance | Free (grace period) | — |
| CP-3 | Customer cancels | After 15 min, before the driver leaves for pickup | 10% of fare (min ₹100) | Owner |
| CP-4 | Customer cancels | After the driver has left for pickup / arrived | 25% of fare + distance travelled to pickup | Owner |
| CP-5 | Customer no-show / goods not ready | Driver waits more than the free waiting time (e.g., 60 min) at pickup | Waiting charges, then may cancel with CP-4 charge | Owner |
| CP-6 | Owner/driver cancels | After acceptance, more than 2 h before pickup | No charge to customer; owner gets a reliability-score penalty | — |
| CP-7 | Owner/driver cancels | Within 2 h of pickup | Penalty (e.g., ₹500) deducted from owner payout + score penalty | Customer (as credit) |
| CP-8 | Driver no-show | Driver doesn't arrive within 60 min of pickup time | Same as CP-7; trip is re-offered to other vehicles | Customer |
| CP-9 | Consignee not available at drop | Driver waits more than the free time | Waiting charges, or return/re-delivery charges | Owner |

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-145 | The system applies the cancellation rules above **automatically**, using the request/trip status and timestamps. | M |
| FR-146 | Before confirming a cancellation, the app clearly shows the **charge or penalty that will apply**. | M |
| FR-147 | Users must choose a **cancellation reason** (list + "Other"). | M |
| FR-148 | Driver arrival at pickup is **verified by geofence** (FR-38) before a customer no-show (CP-5) can be claimed. | M |
| FR-149 | If an owner cancels after accepting, the platform **re-offers the load** to other matching vehicles and notifies the customer. | M |
| FR-150 | Admin can configure grace periods, waiting time, percentages, minimums and penalties **per city / vehicle type**. | M |
| FR-151 | Repeated cancellations (e.g., 3 in 7 days) trigger warnings, then a temporary suspension (see §7.19). | S |
| FR-152 | Users can **dispute** a cancellation charge with evidence. Admin can waive it. | S |

### 7.18 Escrow / Advance Payment

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-153 | When the owner **accepts** a request, the customer is asked to **pay an advance** (configurable: 0%, 20%, 50% or 100% of the fare) within a time limit (e.g., 30 min). If they don't pay, the booking is released. | M |
| FR-154 | The payment is held in **escrow** (a nodal/escrow account with the payment gateway). It is **not** paid to the owner straight away. | M |
| FR-155 | Escrow is **released to the owner** automatically after a successful delivery (delivery OTP + POD), minus the platform commission. | M |
| FR-156 | The remaining balance (if the advance < 100%) is collected at delivery: online, cash or "to-pay" by the consignee. | M |
| FR-157 | If a cancellation happens, the escrow is **split automatically** according to the cancellation rules (§7.17), and refunds go back to the original payment method. | M |
| FR-158 | If a **dispute or damage claim** is raised within the claim window (e.g., 48 h), the escrow is **frozen** until the claim is resolved. | M |
| FR-159 | Owners can request a **trip advance for the driver** (fuel/toll) from the escrow, up to a configurable % (e.g., 30%), once the pickup OTP is verified. | S |
| FR-160 | Both parties can see the escrow status: Pending, Held, Partially released, Released, Refunded, Frozen. | M |

### 7.19 Trust & Safety

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-161 | **Verified badges**: "KYC Verified", "Documents Valid", "Top Rated", "Reliable Owner". These are shown on listings and profiles. | M |
| FR-162 | **Owner Reliability Score (0–100)**, calculated from: request response rate, expired holds, cancellations after acceptance, on-time pickup %, on-time delivery %, damage claims and average rating. | M |
| FR-163 | **Customer Reliability Score**, calculated from: cancellations, no-shows, payment delays, disputes and rating. Owners can see it before accepting a request. | S |
| FR-164 | Search results rank by match, then reliability score. Low-score users get warnings, then reduced visibility, then suspension. | S |
| FR-165 | **Fraud checks**: duplicate accounts (same phone/ID/bank), the same vehicle number on multiple owner accounts, unrealistic prices, fake GPS (mock-location detection), and listings for vehicles with expired documents. | M |
| FR-166 | **Listing moderation**: new owners' first listings and flagged listings go to an admin review queue. | S |
| FR-167 | Users can **report** a user or listing (fake, unsafe, abusive, overcharging). Admin investigates within the SLA. | M |
| FR-168 | Admin can **warn, suspend or permanently block** users and vehicles, with an audit log and a reason shown to the user. | M |
| FR-169 | **Driver identity check**: the driver takes a selfie before starting each trip, which is matched with their KYC photo. | C |
| FR-170 | **Restricted goods list** (e.g., illegal items; hazardous goods without a permit). The customer must declare the goods are not restricted when booking. | M |

### 7.20 Smart Price Suggestion & Demand Heatmap

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-171 | When an owner creates a listing or return-load listing, the system shows a **suggested price range** (low / fair / high) based on route distance, vehicle type, material, weight, fuel cost, tolls, season and recent accepted prices on that route. | S |
| FR-172 | When a customer sends a request, the system shows the **typical price** for that route, so customers can tell whether a price is fair. | S |
| FR-173 | The system shows a **demand heatmap** to owners: areas/cities with many open loads in the next 24–72 h, so they can plan their return loads. | S |
| FR-174 | **Return-load suggestions**: before delivery (based on ETA), the system suggests "X open loads near <Destination> going towards <Home city>". | S |
| FR-175 | **Price alerts**: owners get notified when demand on their preferred routes is high. | C |
| FR-176 | Admin can view and adjust pricing rules, surge factors and minimum/maximum price limits per route. | S |
| FR-177 | Price suggestions are **advisory only**. Owners always set their own final price. | M |

### 7.21 Breakdown / Accident / Emergency Handling During a Trip

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-178 | The driver can report an incident from the Driver App: **Breakdown**, **Accident**, **Tyre puncture**, **Police/RTO check**, **Road blocked**, **Theft/Robbery**, **Medical emergency**. The report includes photos and the GPS location. | M |
| FR-179 | On an incident, the trip status changes to **"On Hold – Incident"**, and the customer, owner and admin are notified immediately with the updated ETA. | M |
| FR-180 | **SOS** (FR-67) also shares the live location with emergency contacts and the admin control tower. | S |
| FR-181 | For long delays (e.g., more than 4 h) or vehicle failure, the owner or admin can arrange a **replacement vehicle (transshipment)**. The goods are handed over with photos + OTP, and **the same shipment continues** with the new vehicle and driver. | S |
| FR-182 | Tracking continues seamlessly after transshipment. The customer sees both vehicle segments on the route history. | S |
| FR-183 | Show a list of **nearby help points** (mechanics, tyre shops, hospitals, police stations) on the driver's map. | C |
| FR-184 | Every incident is logged with a time, location, evidence and resolution, and feeds into claims (§7.23) and reports. | M |
| FR-185 | The extra cost of the replacement vehicle is handled by the policy: owner's responsibility for vehicle failure, shared or insured for accidents. | S |

### 7.22 Digital Transport Documents

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-186 | Auto-generate a **digital Lorry Receipt (LR / Bilty / Consignment Note)** when pickup is confirmed. It includes consignor, consignee, vehicle, driver, goods, quantity, weight, freight, and terms. | M |
| FR-187 | **E-way bill**: auto-generate or attach an e-way bill (via the government API or GSP) when the goods value is above the legal limit, and update the vehicle number on transshipment. | S |
| FR-188 | **Weighbridge slip upload** at pickup (and optionally drop). The system compares it with the declared weight. | S |
| FR-189 | **Overload check**: warn or block if the declared or weighbridge weight is above the vehicle's registered capacity. | M |
| FR-190 | Store all trip documents in one place: LR, e-way bill, invoice, POD, weighbridge slip and photos. They can be downloaded as a single PDF pack. | M |
| FR-191 | **Driver document wallet**: the driver can show the RC, insurance, permit, licence, LR and e-way bill digitally at checkpoints. | S |
| FR-192 | Documents carry a **QR code** to check they are genuine (scan → verification page). | C |

### 7.23 Goods Damage / Loss Claims & Insurance

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-193 | The consignee can record **"Delivered with remarks"** (damaged / short / wet / tampered) with photos at the time of POD. | M |
| FR-194 | The customer can raise a **claim** within the claim window (e.g., 48 h after delivery). Claim types: Damage, Shortage, Loss, Delay penalty. | M |
| FR-195 | Claim workflow: **Raised → Under Review → Owner Response → Decision (Approved / Partially Approved / Rejected) → Settled / Closed**. | M |
| FR-196 | The system collects evidence automatically: pickup photos, POD photos, remarks, incident logs, GPS route, stoppages and temperature (if any). | M |
| FR-197 | The escrow is frozen while a claim is open (FR-158). The approved amount is paid from the escrow or the owner's payout, or by the insurer. | M |
| FR-198 | **Optional goods insurance** at booking through an insurance partner. The premium is shown at booking, and the policy certificate is attached to the trip documents. | S |
| FR-199 | Insured claims are sent to the insurer with all the evidence. Status updates are shown to the customer. | S |
| FR-200 | Claim SLA: first response within 24 h, decision within 7 days (configurable). It escalates to a senior admin if breached. | S |

### 7.24 Owner Expenses & Driver Advances

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-201 | Owners and drivers can log **trip expenses**: fuel, toll, loading/unloading labour, parking, repairs, food/allowance, police/RTO fines. Each expense can have a receipt photo. | S |
| FR-202 | **FASTag integration**: toll charges are fetched automatically for the vehicle and linked to the trip. | C |
| FR-203 | **Driver advance**: the owner gives a cash/UPI advance to the driver per trip, and the driver settles it against expenses at trip end. | S |
| FR-204 | **Trip profit report**: freight earned − commission − expenses = **net profit per trip**, also per vehicle and per month. | S |
| FR-205 | **Fuel efficiency report**: km per litre per vehicle, using fuel entries and GPS distance. | C |
| FR-206 | **Driver payments**: salary or per-trip payment, advances and deductions, with a driver statement. | C |
| FR-207 | Expenses can be exported to Excel or an accounting tool (e.g., Tally). | C |

### 7.25 Business (Corporate) Customer Features

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-208 | Company account with **multiple users and roles**: Admin, Booker, Approver, Finance and Viewer. | S |
| FR-209 | **Booking approval workflow**: bookings above a set amount need an approver's sign-off before the request is sent to owners. | S |
| FR-210 | **Contract rates**: preferred owners and fixed rates per lane (route) for a contract period. | S |
| FR-211 | **Monthly credit billing** with a credit limit, a consolidated invoice and a payment due date (extends FR-69). | S |
| FR-212 | **Bulk booking** via Excel upload. | C |
| FR-213 | **API / ERP integration**: REST APIs and webhooks to create bookings, get status and tracking, and download POD and invoices (e.g., SAP, Oracle, Tally). | C |
| FR-214 | **Cost-centre / branch tagging** on bookings for internal reporting. | C |
| FR-215 | Business dashboard: spend, on-time %, damage rate, top owners and lane-wise costs. | S |

### 7.26 Platform Monetization Features (see §15 Revenue Model)

| ID | Requirement | Priority |
|----|-------------|----------|
| FR-216 | Admin can configure the **commission %** per vehicle type, route type and listing type. Return-load trips can have a lower commission. | M |
| FR-217 | **Owner subscription plans** (e.g., Free / Silver / Gold): more listings, featured placement, lower commission, advanced reports. | S |
| FR-218 | **Featured / boosted listings**: owners pay to show their listing at the top of search for a period. | C |
| FR-219 | **Referral program**: rewards (credit or a commission discount) for referring new owners or customers who complete their first trip. | S |
| FR-220 | **Loyalty points** for customers per completed trip, which can be redeemed as fare discounts. | C |
| FR-221 | Owners get an invoice from the platform for commission and subscription fees (tax-compliant). | M |

---

## 8. Shipment Status Lifecycle

```
Draft → Booked → Driver Assigned → Driver En Route to Pickup → Arrived at Pickup
     → Picked Up (Loaded) → In Transit → Arrived at Drop → Delivered (POD captured) → Completed (Paid & Rated)

Exception states: Cancelled | Pickup Failed | Delivery Failed | Returned | On Hold | On Hold – Incident | Transshipped | Disputed | Claim Open
```

**Booking Request lifecycle (Purposes 1 & 2):**

```
Requested ─┬─ Accept ───────────────────────────────► Accepted → Shipment created (enters the lifecycle above)
           ├─ Reject ───────────────────────────────► Rejected (customer notified)
           ├─ Will Be Back Soon ─► On Hold (30-min countdown)
           │                          ├─ Accept within 30 min ─► Accepted → Shipment created
           │                          ├─ Reject within 30 min ─► Rejected
           │                          └─ No decision in 30 min ─► Expired (never auto-accepted)
           ├─ Cancelled by customer (allowed while Requested / On Hold)
           └─ No response in response window ─► Expired
```

**Vehicle availability lifecycle:**

```
Registered → Verified → Listed (Ready for Transport) → Booked → On Trip → Delivered at Destination
     → [Owner: Yes] Available for Return Load (at destination) → Booked → On Trip → ... (repeats)
     → [Owner: No]  Returning Empty / Offline
```

| Status | Triggered by | Notification to |
|--------|--------------|-----------------|
| Booked | Goods Owner | Goods Owner, Transporter |
| Driver Assigned | System / Transporter | Goods Owner |
| Arrived at Pickup | Driver (geofence-validated) | Goods Owner |
| Picked Up | Driver + Pickup OTP | Goods Owner, Consignee |
| In Transit | System | Goods Owner, Consignee (tracking link) |
| Arriving Soon (e.g., 15 min) | System (ETA) | Consignee |
| Delivered | Driver + Delivery OTP + POD | Goods Owner, Consignee, Transporter |
| Return Load Prompt | System (on Delivered) | Vehicle Owner, Driver |
| Booking / Pickup Request Received | Goods Owner / Customer | Vehicle Owner |
| Request Accepted / Rejected / Expired | Vehicle Owner / System | Goods Owner / Customer |
| Request On Hold ("Will Be Back Soon") | Vehicle Owner | Goods Owner / Customer (with 30-min countdown) |
| Hold reminder (15 min / 5 min left) | System | Vehicle Owner |
| Delayed | System (ETA breach) | Goods Owner, Admin |

---

## 9. Non-Functional Requirements

| ID | Category | Requirement |
|----|----------|-------------|
| NFR-01 | Performance | API response ≤ 500 ms (p95); map/location refresh ≤ 2 sec after the update is received. |
| NFR-02 | Scalability | Support 10,000 concurrent active trips at launch and scale horizontally to 100,000+. |
| NFR-03 | Availability | 99.9% uptime for tracking and booking services. |
| NFR-04 | Security | HTTPS/TLS 1.2+, encryption at rest, OWASP Top 10 compliance, JWT/OAuth2 authentication, rate limiting. |
| NFR-05 | Privacy | Driver location is shared only during an active trip. Phone numbers are masked. Comply with data-protection law (e.g., DPDP Act / GDPR). |
| NFR-06 | Battery & Data | The Driver App uses optimized background location (adaptive frequency) and stays under 5% battery drain per hour. |
| NFR-07 | Offline | The Driver App works with poor network: it queues status updates, POD and GPS points, and syncs later. |
| NFR-08 | Usability | Simple UI for drivers with large buttons, regional languages and voice prompts. The booking flow is ≤ 5 steps. |
| NFR-09 | Accessibility | Web portal follows WCAG 2.1 AA. |
| NFR-10 | Compatibility | Android 8+, iOS 14+, latest 2 versions of Chrome/Edge/Safari/Firefox. |
| NFR-11 | Data Retention | Trip and location history kept for 12 months (configurable). POD and invoices kept as per tax law. |
| NFR-12 | Observability | Centralized logging, monitoring, alerting and crash reporting. |
| NFR-13 | Backup & DR | Daily backups. RPO ≤ 15 min, RTO ≤ 1 hour. |
| NFR-14 | Localization | Multiple currencies, time zones, distance units (km/miles) and languages. |

---

## 10. Integrations

| Integration | Purpose | Example Providers |
|-------------|---------|-------------------|
| Maps & Navigation | Map display, geocoding, routing, ETA, traffic | Google Maps Platform, Mapbox, HERE |
| Payments | Collect payments, refunds, payouts | Razorpay, Stripe, PayPal |
| SMS / OTP | OTP and status SMS | Twilio, MSG91 |
| WhatsApp | Notifications & tracking link | WhatsApp Business API |
| Push Notifications | App alerts | Firebase Cloud Messaging, APNs |
| Masked Calling | Privacy calls | Exotel, Twilio |
| GPS / Telematics | Hardware vehicle tracking | Any device supporting HTTP/MQTT/TCP |
| Govt. / Compliance | E-way bill, vehicle/DL verification | E-way bill portal, VAHAN/SARATHI (India) |
| Email | Invoices, POD, reports | SendGrid, AWS SES |
| Escrow / Nodal account | Hold customer payments until delivery | Razorpay Route/Escrow, Cashfree, Stripe Connect |
| KYC verification | Aadhaar/PAN/DL/RC verification APIs | Digilocker, IDfy, Signzy, VAHAN/SARATHI |
| E-way bill / GSP | Generate and update e-way bills | NIC e-way bill API via a GSP (e.g., ClearTax, Masters India) |
| FASTag | Fetch toll transactions per vehicle | Bank/NPCI FASTag APIs |
| Insurance | Goods-in-transit insurance and claims | Insurance partner APIs (e.g., Digit, ICICI Lombard) |
| Accounting export | Expense and invoice export | Tally, Zoho Books |

---

## 11. Key Data Entities

| Entity | Key Attributes |
|--------|----------------|
| User | id, name, phone, email, role, status, language |
| Company | id, name, tax id, billing address, users |
| Vehicle | id, number, type, capacity, body type, documents, status, transporter id |
| Vehicle Listing | id, vehicle id, owner id, listing type (Regular / Return Load), material types, capacity (qty + unit), FTL/PTL, remaining capacity, price model, price, negotiable flag, available location, available from/until, preferred destinations, pickup radius, source trip id (for return load), status |
| Load Requirement | id, goods owner id, material, quantity, from, to, date, budget, status |
| Booking / Pickup Request | id, listing id, requester id, pickup, drop, material, quantity, offered price, counter-offer, status (Requested / On Hold / Accepted / Rejected / Cancelled / Expired), response deadline, hold started at, hold expires at (hold start + 30 min), reject reason |
| Driver | id, user id, licence, documents, rating, assigned vehicle |
| Shipment / Booking | id, owner id, pickup(s), drop(s), goods details, vehicle type, price, status, schedule |
| Trip | id, shipment id, driver id, vehicle id, start/end time, distance, route |
| Location Ping | trip id, lat, lng, speed, heading, accuracy, timestamp |
| Proof of Delivery | trip id, receiver name, signature, photos, OTP verified, location, time |
| Payment / Invoice | id, shipment id, amount, tax, method, status, invoice PDF |
| Rating / Ticket | id, trip id, score, comments, issue type, status |
| Escrow Transaction | id, shipment id, amount, advance %, status (Pending / Held / Partially Released / Released / Refunded / Frozen), release date |
| Cancellation | id, request/trip id, cancelled by, reason, rule applied (CP-1 – CP-9), charge, penalty, timestamp |
| Incident | id, trip id, type, location, photos, status, replacement vehicle id, resolution |
| Transport Document | id, trip id, type (LR / e-way bill / invoice / POD / weighbridge / insurance), number, file, QR code |
| Claim | id, trip id, type, amount claimed, evidence, status, decision, settled amount, insurer reference |
| Expense / Driver Advance | id, trip id, vehicle id, driver id, category, amount, receipt, settled flag |
| Reliability Score | user id, score, components (response rate, cancellations, expired holds, on-time %, claims, rating), updated at |
| Subscription / Plan | id, owner id, plan, start/end, benefits, payment status |
| Company User & Approval | company id, user id, role, approval limit, approval status |

---

## 12. Technology Stack (decided, see the HLD)

> Full details, reasons and architecture are in [Transport_Platform_HLD.md](./Transport_Platform_HLD.md).

| Layer | Decision |
|-------|----------|
| Mobile Apps | **Flutter (Dart)**: one codebase for the Customer, Owner and Driver apps on Android + iOS |
| Web App (backend & build) | **Java 21 + Spring Boot 3 + Maven** (multi-module, Spring Modulith) |
| Web App (UI) | **React + TypeScript**, built through Maven (frontend-maven-plugin); Thymeleaf for the public tracking page |
| Backend services | Core Service (modular monolith) + Tracking Service + Notification Service + Spring Cloud Gateway |
| Real-time Tracking | REST batch GPS ingest; Spring WebSocket/STOMP to clients; Redis for latest location |
| Database | PostgreSQL + PostGIS (geo search) |
| Location History | TimescaleDB |
| Messaging | Apache Kafka (AWS MSK) |
| Timers (30-min hold etc.) | Quartz Scheduler (clustered) |
| Cloud | AWS Mumbai (EKS, RDS, ElastiCache, MSK, S3, CloudFront); DR in Hyderabad |
| CI/CD & Testing | Azure DevOps / GitHub Actions; JUnit 5, Testcontainers, RestAssured, Playwright (web), Flutter integration_test + Appium/Maestro (mobile), Gatling |

---

## 13. Release Plan (Phased)

| Phase | Scope |
|-------|-------|
| **Phase 1: MVP** | Registration/OTP, KYC, vehicle & driver onboarding, **Vehicle Availability Listing (material, quantity, price) + search + booking request with owner Accept/Reject/Will Be Back Soon**, **Return Load prompt at destination + re-listing + owner decision on pickup requests**, booking (single pickup/drop), pickup OTP, **live tracking + ETA + share link**, delivery OTP + POD, notifications, **cancellation policy**, **advance payment into escrow**, basic payments & invoice, **digital LR + overload check**, **incident reporting**, **basic damage claims**, **verified badges + reliability score + fraud checks**, commission setup, **legal & compliance (consent, T&C, account deletion)**, admin portal, ratings |
| **Phase 2** | Multi-stop trips, PTL capacity sharing, counter-offers/negotiation, Load Requirement posting, auto-matching of return loads, pre-announced return loads, **smart price suggestion & demand heatmap**, **transshipment**, **e-way bill & weighbridge**, **goods insurance**, **owner expenses & driver advances**, **owner subscriptions & referrals**, **business accounts (multi-user, approvals, credit billing)**, masked calling & chat, geofence/deviation alerts, offline sync improvements, earnings & payouts, reports |
| **Phase 3** | Bulk booking, ERP/API integration, recurring bookings, GPS device integration, FASTag, IoT sensors, route optimization, featured listings, loyalty points, QR-verified documents, driver selfie check, AI-based demand & pricing |

---

## 14. Acceptance Criteria (Key Features)

**AC-01: Live Tracking**
- **Given** a trip is "In Transit", **when** the Goods Owner opens the shipment, **then** the vehicle's current location, route and ETA are shown, and the location refreshes at least every 30 seconds.

**AC-02: Pickup Confirmation**
- **Given** the driver is within the pickup geofence, **when** the driver enters the correct pickup OTP and uploads goods photos, **then** the status changes to "Picked Up" and the Goods Owner is notified.
- An incorrect OTP is rejected. After 3 failed attempts, admin is alerted.

**AC-03: Delivery & POD**
- **Given** the driver is at the drop location, **when** the consignee's OTP is verified and the POD (signature + photo) is captured, **then** the status changes to "Delivered" and a POD PDF is sent to the Goods Owner.

**AC-04: Tracking Link**
- A tracking link shared with the consignee opens without login, shows live location and ETA, and expires after delivery.

**AC-05: Offline Driver**
- If the driver loses network for 10 minutes, the GPS points are stored locally and uploaded when the network returns. The route history shows no gaps.

**AC-06: Vehicle Availability Listing (Purpose 1)**
- **Given** a verified Vehicle Owner, **when** they publish a listing with material type, quantity, price, available location and date, **then** the listing appears in Goods Owner search results that match those filters.
- A booking request with a material type that isn't accepted, or a quantity above capacity, is blocked with a clear message.
- **When** the Vehicle Owner accepts a booking request, **then** a shipment is created and the Goods Owner is notified. **When** the owner rejects it or doesn't respond in time, the Goods Owner is notified and no shipment is created.

**AC-07: Return Load from Destination (Purpose 2)**
- **Given** a trip is marked Delivered at destination D, **then** the Vehicle Owner is prompted to make the vehicle available for the next pickup.
- **When** the owner selects "Yes", **then** a Return Load listing is created with available location = D, pre-filled from the previous listing and editable before publishing.
- **Given** a customer near D sends a pickup request, **then** the vehicle is **not** assigned until the Vehicle Owner taps **Accept**. On Accept, a new trip (D → customer's location) is created with live tracking. On Reject, the customer is notified.
- **When** the owner selects "No", the vehicle is not shown in any search.

**AC-08: Owner Response: Accept / Reject / Will Be Back Soon**
- **Given** a new booking or pickup request, **then** the owner sees the **Accept**, **Reject** and **Will Be Back Soon** buttons.
- **When** the owner taps **Will Be Back Soon**, **then** the request status is **On Hold**, the customer sees a 30-minute countdown, and the owner sees only Accept and Reject.
- **When** the owner taps **Accept** within 30 minutes, **then** a shipment/trip is created. **When** they tap **Reject**, the request is closed and the customer is notified.
- **Given** the owner makes no decision within **30 minutes** of "Will Be Back Soon", **then** the request becomes **Expired**, is **not** auto-accepted, and the customer is shown other vehicles.
- Reminders reach the owner at 15 minutes and 5 minutes before the hold ends.

**AC-09: Cancellation Policy**
- **Given** a customer cancels 10 minutes after the owner accepted, **then** no charge applies (grace period CP-2).
- **Given** the driver has arrived at pickup (geofence-verified), **when** the customer cancels, **then** the CP-4 charge is shown before confirmation and credited to the owner after cancellation.
- **Given** an owner cancels within 2 h of pickup, **then** the penalty is deducted from the owner's payout, the owner's reliability score drops, and the load is re-offered to other vehicles.

**AC-10: Escrow**
- **Given** the owner accepts and the customer pays the advance, **then** the escrow status is **Held** and the owner can see "Payment secured".
- **When** the delivery OTP and POD are completed and no claim is raised within the claim window, **then** the escrow (minus commission) is released to the owner.
- **When** a damage claim is raised within the claim window, **then** the escrow is **Frozen** until the claim is resolved.

**AC-11: Breakdown & Transshipment**
- **When** the driver reports a breakdown, **then** the trip status changes to "On Hold – Incident" and the customer gets a notification with the updated ETA.
- **When** a replacement vehicle takes over, **then** the same shipment continues with the new vehicle, and the route history shows both vehicles.

**AC-12: Digital LR & Overload Check**
- **When** the pickup OTP is verified, **then** a digital LR (PDF) is generated and visible to the customer, owner and driver.
- **Given** the declared weight is above the vehicle's registered capacity, **then** the booking request is blocked with an overload message.

**AC-13: Reliability Score & Fraud**
- **Given** an owner lets 3 holds expire in 7 days, **then** their reliability score drops and they get a warning.
- **Given** a vehicle number is already registered to another owner, **then** registration is blocked and sent to admin review.

---

## 15. Revenue Model (How the Platform Earns Money)

| Stream | Description | Suggested Default | Phase |
|--------|-------------|-------------------|-------|
| Commission per trip | % of freight on every completed trip, deducted from escrow | 5–8% (return loads 3–5%) | 1 |
| Owner subscription | Monthly plans with benefits (more listings, lower commission, featured placement, reports) | Free / Silver / Gold | 2 |
| Featured listings | Owners pay to appear at the top of search | Per day / per week | 3 |
| Convenience fee | Small fee to the customer for online payment / escrow protection | Flat ₹20–₹50 | 2 |
| Insurance commission | Share of the goods insurance premium from the insurance partner | As per partner agreement | 3 |
| Business plans | Corporate accounts: credit billing, APIs, dedicated support | Annual contract | 3 |
| Value-added services | Loading labour, packaging, warehousing partners, fuel cards, FASTag | Referral margin | 3 |

**Growth levers:** referral rewards (FR-219), loyalty points (FR-220), first-trip discount, zero commission for an owner's first N trips at launch.

---

## 16. Screen List & User Journeys

### 16.1 Screen List per App

> Which features belong to the app, the web, or both is decided in **§6.1 – §6.6** (A1–A22 app only, W1–W20 web only, C1–C30 common).

| App | Screens |
|-----|---------|
| **Vehicle Owner App / Portal** | Splash & Language · Login (OTP) · Registration & KYC · Dashboard (today's requests, active trips, earnings) · My Vehicles (list / add / edit / documents) · My Drivers · Create Listing (vehicle, material, quantity, price, location, date, routes) · My Listings (active / paused / expired) · **Requests Inbox (Accept / Reject / Will Be Back Soon + countdown)** · Return-Load Prompt · Price Suggestion & Demand Heatmap · Live Fleet Map · Trip Detail (timeline, documents, POD) · Expenses & Driver Advances · Earnings, Escrow & Payouts · Reliability Score · Claims & Disputes · Subscription Plans · Notifications · Profile & Settings · Help |
| **Driver App** | Login · Today's Trip · Navigation to Pickup · Arrived at Pickup · Pickup OTP + Goods Photos + Weighbridge Slip · In-Transit (map, ETA) · Incident / SOS · Arrived at Drop · Delivery OTP + POD (signature, photos, remarks) · Expenses Entry · Document Wallet · Trip History · Return-Load Prompt (if allowed by owner) · Profile |
| **Customer (Goods Owner) App / Web** | Login · Home (Search vehicles / Post load) · Search Results (list + map) · Listing Detail · Booking Request Form · **Request Status (Requested / On Hold countdown / Accepted / Rejected / Expired)** · Advance Payment / Escrow · My Shipments · **Live Tracking** · Share Tracking Link · Trip Documents (LR, e-way bill, invoice, POD) · Rate & Review · Claims · Saved Addresses · Business Users & Approvals · Reports · Wallet / Refunds · Help |
| **Consignee (Public Tracking Page)** | Live Tracking · ETA · Driver & Vehicle info (masked) · Delivery OTP display · Delivery remarks |
| **Admin Portal** | Dashboard · Control Tower (live map + alerts) · User / Owner / Driver / Vehicle Management · KYC & Listing Moderation Queue · Trips & Requests · Escrow & Payments · Payouts · Cancellations & Penalties · Claims & Disputes · Pricing Rules & Commission · Cancellation Policy Config · Subscription Plans · Fraud Alerts · Reports · Content (FAQ, T&C) · Roles & Audit Log |

### 16.2 Key User Journeys

**J1: Owner lists a vehicle (Purpose 1)**
Login → My Vehicles → select verified vehicle → Create Listing → choose material types → enter quantity / FTL-PTL → see suggested price → set price (fixed/negotiable) → set location, date, routes → Publish → listing live in search.

**J2: Customer books a listed vehicle**
Login → Search (from, to, date, material, quantity) → filter/sort → open listing → Send Booking Request → owner taps Accept / Reject / Will Be Back Soon (≤ 30 min) → Accepted → pay advance (escrow) → driver assigned → shipment created.

**J3: Pickup → Tracking → Delivery**
Driver navigates → Arrived at Pickup (geofence) → Pickup OTP + photos + weighbridge slip → LR generated → In Transit (live tracking, ETA, share link) → Arrived at Drop → Delivery OTP + POD → escrow released after the claim window → customer rates the owner.

**J4: Return load from destination (Purpose 2)**
Delivered at D → prompt "Available for next pickup at D?" → Yes → edit material, quantity, price, direction → Return Load listing live → customers near D send requests / system matches loads → owner Accept / Reject / Will Be Back Soon → Accepted → new trip D → customer's location → (repeats).

**J5: Breakdown during a trip**
Driver reports breakdown → customer and admin notified with new ETA → (if long delay) replacement vehicle assigned → goods handed over with OTP + photos → tracking continues → delivered.

**J6: Damage claim**
POD with remarks / claim raised within 48 h → escrow frozen → evidence collected automatically → owner responds → admin decides → settlement from escrow or insurer → claim closed.

---

## 17. Legal & Compliance

| ID | Requirement | Priority |
|----|-------------|----------|
| LC-01 | **Location-tracking consent**: drivers must give explicit consent. Location is tracked **only during active trips** and while "on duty", and a clear indicator shows when tracking is on. | M |
| LC-02 | Use background location **only as allowed by the Google Play and Apple App Store policies**, with a clear explanation in the app and the store listing. | M |
| LC-03 | **Terms & Conditions, Privacy Policy, Cancellation & Refund Policy** and **Restricted Goods Policy** are accepted at sign-up, with versions and timestamps stored. | M |
| LC-04 | **Account deletion** from inside the app and web (required by app stores). Data is deleted or anonymised, except records that must be kept by law (invoices, tax, trip records). | M |
| LC-05 | Comply with data-protection law: **India DPDP Act 2023** (and GDPR if launching in the EU). This covers consent management, data-access/correction requests and breach notification. | M |
| LC-06 | **PII protection**: masked phone numbers, encrypted KYC documents, and role-based access to personal data. Access to KYC documents is logged. | M |
| LC-07 | **Payments compliance**: PCI-DSS via the payment gateway (no card data stored on the platform), and RBI guidelines for escrow/nodal accounts and payouts. | M |
| LC-08 | **Tax compliance**: GST invoices for freight and commission, TDS where applicable, and e-invoicing if turnover requires it. | M |
| LC-09 | **Transport law**: vehicle permits, RC, insurance, PUC and fitness validity are checked (VAHAN). The driver licence class matches the vehicle class (SARATHI). E-way bill rules apply. | M |
| LC-10 | **Data retention policy**: location history for 12 months, financial records for 8 years (or as the law requires), and KYC for as long as the account is active + the legal period. | M |
| LC-11 | **Grievance officer** contact details published in the app (as required by Indian IT Rules), with a complaint SLA. | M |
| LC-12 | **Accessibility & language**: important legal texts are available in the supported regional languages. | S |

---

## 18. Risks & Mitigation

| # | Risk | Impact | Likelihood | Mitigation |
|---|------|--------|------------|------------|
| R1 | **Not enough vehicle owners/listings at launch** (chicken-and-egg problem) | High | High | Launch in 1–2 cities/routes; onboard owners first with zero commission for the first N trips; field sales team; referral rewards |
| R2 | **Owners ignore requests or let holds expire** | High | Medium | 30-min hold limit, reminders, reliability score, ranking penalty, one-tap actions from notifications |
| R3 | **GPS gaps** (no network, driver closes app, battery saver) | High | Medium | Offline buffering (FR-49), foreground service, battery-optimization prompts, hardware GPS fallback (FR-50), "GPS lost" alerts |
| R4 | **Payment disputes / non-payment** | High | Medium | Escrow (§7.18), digital LR/POD evidence, claim workflow |
| R5 | **Fake owners / fraudulent listings / goods theft** | High | Low–Medium | KYC + VAHAN/SARATHI checks, fraud rules (FR-165), moderation, insurance, geofenced OTP handovers |
| R6 | **Low digital literacy among drivers** | Medium | High | Simple UI, regional languages, voice prompts, large buttons, onboarding videos, call-centre support |
| R7 | **Pricing disputes / unfair prices** | Medium | Medium | Price suggestion (§7.20), transparent breakdown, negotiable flag |
| R8 | **Regulatory changes** (e-way bill, data protection) | Medium | Medium | Configurable rules, legal review each quarter, modular integrations |
| R9 | **Third-party API costs** (maps, SMS) growing with scale | Medium | High | Smart location sampling, caching, map-provider abstraction, WhatsApp/push before SMS |
| R10 | **Scalability during peak seasons** | Medium | Medium | Cloud auto-scaling, load testing before release, queue-based architecture |
| R11 | **Security breach / data leak** | High | Low | Encryption, VAPT before go-live, OWASP checks, least-privilege access, audit logs |

---

## 19. Testing / QA Strategy & UAT

### 19.1 Test Types

| Test Type | Scope | Tools (suggested) |
|-----------|-------|-------------------|
| Unit tests | Business logic: pricing, cancellation rules, hold timer, escrow split, reliability score | Jest / JUnit / xUnit |
| API tests | All REST/WebSocket APIs, contracts, error codes | Postman/Newman, Playwright API, REST Assured |
| Web UI automation | Owner, Customer and Admin portals: critical journeys J1–J6 | Playwright + Cucumber (BDD) |
| Mobile automation | Driver & Customer apps on Android/iOS | Appium / Maestro, real-device cloud (BrowserStack / Sauce Labs) |
| GPS / location tests | Mock routes, geofence entry/exit, offline buffering, route deviation, mock-location detection | Emulator GPS playback, route simulators |
| Time-based tests | 30-min hold expiry, reminders at 15/5 min, response window, claim window, listing expiry | Clock mocking, scheduler tests |
| Payment tests | Advance, escrow hold/release/freeze/split, refunds, payouts | Payment-gateway sandbox |
| Performance / load | 10k concurrent trips, location pings per second, search latency | k6 / JMeter / Gatling |
| Security | OWASP Top 10, auth/session, IDOR, PII exposure, VAPT | OWASP ZAP, Burp Suite, third-party VAPT |
| Accessibility | WCAG 2.1 AA on web | axe-core, Lighthouse |
| Compatibility | Android 8+, iOS 14+, major browsers, low-end devices, 2G/3G network | Device cloud, network throttling |
| Notification tests | Push/SMS/WhatsApp/email for every status | Provider sandboxes, test inboxes |
| UAT | Business sign-off by real owners, drivers and customers on pilot routes | UAT scripts, feedback forms |

### 19.2 Requirements Traceability Matrix (sample)

| Requirement | Acceptance Criteria | Test Case IDs (example) | Test Type |
|-------------|---------------------|-------------------------|-----------|
| FR-43 – FR-49 Live tracking | AC-01, AC-05 | TC-TRK-001 … 020 | Mobile, GPS, Web UI |
| FR-37 – FR-40 Pickup | AC-02 | TC-PCK-001 … 010 | Mobile, API |
| FR-56 – FR-61 Delivery & POD | AC-03 | TC-DLV-001 … 012 | Mobile, API |
| FR-90 – FR-113 Vehicle Listing | AC-06 | TC-LST-001 … 030 | Web UI, API |
| FR-114 – FR-131 Return Load | AC-07 | TC-RTL-001 … 025 | Web UI, Mobile, API |
| FR-135 – FR-144 Accept/Reject/Will Be Back Soon | AC-08 | TC-RSP-001 … 015 | Time-based, API, UI |
| FR-145 – FR-152 Cancellation | AC-09 | TC-CNL-001 … 020 | Unit, API |
| FR-153 – FR-160 Escrow | AC-10 | TC-ESC-001 … 020 | Payment, API |
| FR-178 – FR-185 Breakdown | AC-11 | TC-INC-001 … 010 | Mobile, API |
| FR-186 – FR-192 Documents | AC-12 | TC-DOC-001 … 010 | API, UI |
| FR-161 – FR-170 Trust & Safety | AC-13 | TC-TNS-001 … 015 | Unit, API |

> A full traceability matrix is kept in the test management tool (e.g., Azure DevOps Test Plans / Jira Xray). Every **M (Must)** requirement must be linked to at least one passing test case before release.

### 19.3 Definition of Done (per feature)

- [ ] Code reviewed and merged; unit tests pass with ≥ 80% coverage on business logic
- [ ] API and UI automated tests written and passing in CI
- [ ] Acceptance criteria verified by QA on the test environment
- [ ] Works on supported Android/iOS versions and browsers
- [ ] No open Critical/High bugs; Medium bugs accepted by the Product Owner
- [ ] Security checks pass (no new OWASP issues)
- [ ] Performance within NFR limits
- [ ] User-facing texts translated; help/FAQ updated
- [ ] Product Owner sign-off

### 19.4 UAT & Go-Live Criteria

1. **Pilot**: 1–2 cities/routes, 50+ owners, 100+ vehicles, 20+ business customers, for 4 weeks.
2. **Exit criteria**: ≥ 95% of UAT scripts pass; 0 Critical / 0 High open bugs; tracking uptime ≥ 99.5% during the pilot; payments reconcile at 100%.
3. **Sign-off** from Business, Operations, Finance and Legal before public launch.
4. **Rollback plan** and hyper-care support (2 weeks) after go-live.

---

## 20. Assumptions

1. Drivers have an Android/iOS smartphone with GPS and mobile data.
2. Goods Owners and consignees have a mobile number that can receive OTP/SMS.
3. The first launch targets one country/region, with its currency, taxes and languages.
4. Maps, SMS and payment services come from third-party providers on a paid plan.

## 21. Open Questions (to confirm with business)

1. ✅ *Answered:* **Marketplace model**. Vehicle owners list their vehicles and decide which loads to accept. Open point: will the platform also run its own fleet?
2. Target segments: intra-city (mini trucks), inter-city / long-haul (FTL/PTL), or both?
3. Launch countries/cities, languages and currency?
4. Is **counter-offer / negotiation** required in the MVP, or only the owner's listed price?
5. Should drivers be tracked by the **app only**, or also by **hardware GPS devices**?
6. Is Cash on Delivery / freight-to-pay required?
7. Are there compliance needs such as e-way bill or hazardous goods permits?
8. Which brand name, colours and app store accounts will be used?
9. Expected volume at launch (trips/day, number of vehicles)?
10. Budget and target launch date for MVP?
11. ✅ *Answered:* The owner has three options: **Accept**, **Reject** and **Will Be Back Soon**. After "Will Be Back Soon", the owner must Accept or Reject **within 30 minutes**, or the request expires (§7.16 E). *Still to confirm:* how long a request waits before the owner takes **any** action (e.g., 30 min / 1 h)?
12. What maximum pickup radius around the destination should be used for return loads (e.g., 10 / 25 / 50 km)?
13. Should the platform charge a commission on return-load trips (maybe a lower rate to encourage them)?
14. Can one vehicle carry loads from multiple customers on the same trip (PTL)?
15. What advance % should customers pay into escrow (0 / 20 / 50 / 100%)? Can it differ for business accounts?
16. Should the suggested cancellation charges and penalties in §7.17 be the launch values?
17. What commission % should apply to normal trips and to return-load trips (§15)?
18. Which insurance partner will provide goods insurance? Is it optional or mandatory for high-value goods?
19. Who pays for the replacement vehicle after a breakdown (owner / platform / insurer)?
20. Should drivers without smartphones be supported (e.g., IVR or SMS-based updates)?
21. For the MVP, should the **Vehicle Owner Web Portal** be built together with the Owner App, or should owners start app-only (with the web portal in Phase 2 for fleet owners)? Is a **read-only Admin mobile app** needed?

## 22. Glossary

| Term | Meaning |
|------|---------|
| Goods Owner / Shipper | The person or company sending the goods |
| Consignee | The receiver of the goods |
| Transporter | Owner/operator of transport vehicles |
| POD | Proof of Delivery: signature, photo and OTP captured at delivery |
| ETA | Estimated Time of Arrival |
| Geofence | A virtual boundary around a location used to auto-detect arrival/exit |
| FTL / PTL | Full Truck Load / Part Truck Load |
| KYC | Know Your Customer: identity/document verification |
| MVP | Minimum Viable Product: first release with core features |
| Vehicle Availability Listing | A vehicle owner's post saying a vehicle is ready for transport, with material types, quantity/capacity, price, location and time |
| Return Load / Backhaul | A new load picked up near the destination after delivery, so the vehicle doesn't return empty |
| Booking / Pickup Request | A goods owner's request to use a listed vehicle; the vehicle owner must accept it |
| Will Be Back Soon / On Hold | The owner's "need time to decide" response; they must Accept or Reject within 30 minutes or the request expires |
| Escrow | Customer payment held safely by the platform/payment partner and released to the owner after delivery |
| LR / Bilty / Consignment Note | The transport receipt for goods handed to the carrier |
| E-way bill | Government document needed to move goods above a set value (India) |
| Transshipment | Moving goods from one vehicle to another during a trip (e.g., after a breakdown) |
| Reliability Score | A 0–100 score showing how dependable an owner or customer is |
| FASTag | Electronic toll payment tag on vehicles (India) |
| VAHAN / SARATHI | Indian government databases for vehicle registration and driving licences |
| UAT | User Acceptance Testing: business users check the system before go-live |
| DPDP Act | India's Digital Personal Data Protection Act, 2023 |
