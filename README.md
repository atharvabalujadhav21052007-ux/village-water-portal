# 💧 Gram Jal — Village Water Management & Emergency Portal

> Smart Gram Panchayat Water Conservation, Live Geospatial Issue Reporting, Real-Time Emergency Siren Alerts, and Multi-Role Administrative Oversight.

<p align="center">
  <img src="docs/images/admin_dashboard.png" width="31%" alt="Admin Oversight Dashboard" />
  <img src="docs/images/sarpanch_dashboard.png" width="31%" alt="Sarpanch Task Verification" />
  <img src="docs/images/citizen_report.png" width="31%" alt="Citizen Issue Report Screen" />
</p>

<p align="center">
  <a href="https://villagewatermanagementportal.vercel.app"><img src="https://img.shields.io/badge/Vercel-Live%20Deployment-black?logo=vercel" alt="Vercel Live" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Platform-Web%20%7C%20PWA%20%7C%20Android%20APK-blue" alt="Platform: Web | PWA | Android APK" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Node.js-%3E%3D18.0.0-green" alt="Node.js: >=18" /></a>
  <a href="#"><img src="https://img.shields.io/badge/Database-MongoDB%20Atlas-forestgreen" alt="MongoDB" /></a>
  <a href="#"><img src="https://img.shields.io/badge/License-MIT-yellow" alt="License: MIT" /></a>
</p>

---

## 📸 Platform UI Showcase

| Admin Oversight & Live Siren | Sarpanch Task Verification | Live Village Tracking |
|:---:|:---:|:---:|
| <img src="docs/images/admin_dashboard.png" width="100%" /> | <img src="docs/images/sarpanch_dashboard.png" width="100%" /> | <img src="docs/images/live_user_tracking.png" width="100%" /> |
| Real-time alerts, siren triggers, and issue resolutions | One-click work order assignment, before/after photo audit | GPS telemetry of field technicians and civic workers |

| Citizen Issue Reporting | Village Impact & Progress | GIS Water Analytics Map |
|:---:|:---:|:---:|
| <img src="docs/images/citizen_report.png" width="100%" /> | <img src="docs/images/village_home.png" width="100%" /> | <img src="docs/images/analytics_map.png" width="100%" /> |
| Geotagged camera capture with offline queue fallback | Public water metrics, supply schedule, and tank levels | Real-time sensor heatmap and pipeline status |

---

## 🌟 Core Features

- **Civic Issue Reporting**: Residents can capture geotagged photos of pipeline bursts, tap leakages, or contaminated water with instant Cloudinary upload and base64 offline resilience.
- **Role-Based Portals**:
  - **Resident / Citizen**: Report issues, track ticket progress, view daily supply hours.
  - **Sarpanch / Village Head**: Review pending complaints, verify contractor completions, audit before/after photos.
  - **Admin / Engineer**: Oversee water grid telemetry, manage user permissions, clear logs, and broadcast village emergency alarms.
- **High-Intensity Emergency Siren Broadcast**: Native Android background alarm service with wake-lock, vibration patterns, and audio override for urgent flood or contamination warnings.
- **Native Android APK (`android/`)**: Built with Capacitor 8.5 with native push notification support and PWA service worker background sync.
- **Cloud-Ready Infrastructure**: Express.js serverless architecture tailored for Vercel, MongoDB Atlas persistence, and Cloudinary media storage.

---

## 🛠️ Tech Stack

- **Frontend**: HTML5, Vanilla JavaScript, CSS3 Responsive Grid, PWA Service Worker
- **Backend**: Node.js, Express.js (Vercel Serverless Function compatible)
- **Database**: MongoDB Atlas with Mongoose ODM
- **Mobile Runtime**: Capacitor Android (SDK 34+)
- **Storage**: Cloudinary Cloud Media Engine
- **Auth**: Google OAuth 2.0 + Persistent Session Storage

---

## 🚀 Getting Started

### 1. Clone & Install
```bash
git clone https://github.com/atharvabalujadhav21052007-ux/village-water-portal.git
cd village-water-portal
npm install
```

### 2. Configure Environment
Create a `.env` file in the root directory:
```env
GOOGLE_CLIENT_ID=your_google_client_id
MONGO_URI=your_mongodb_connection_uri
CLOUDINARY_CLOUD_NAME=your_cloudinary_name
CLOUDINARY_API_KEY=your_cloudinary_key
CLOUDINARY_API_SECRET=your_cloudinary_secret
```

### 3. Run Locally
```bash
npm start
```
Access the application at `http://localhost:3000`.

### 4. Build Android APK
```bash
cd android
./gradlew assembleDebug
```
The APK will be generated at `android/app/build/outputs/apk/debug/app-debug.apk`.

---

## 📄 License
MIT © [Atharva Jadhav](https://github.com/atharvabalujadhav21052007-ux)
