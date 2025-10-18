# Super Emergency Dialer - Project Overview

## Purpose
Super Emergency Dialer is an Android phone application built on top of Fossify Phone, designed to provide elderly users with immediate assistance during phone calls, particularly to prevent fraud and provide emergency support.

## Key Features
1. **In-Call Emergency Button**: Large red emergency button visible during active calls that triggers conference call with emergency contact
2. **Emergency Contact Management**: Support for up to 4 emergency contacts with round-robin calling capability
3. **Home Screen Widget**: Android widget for one-touch emergency contact dialing
4. **Location Services**: SMS/WhatsApp location sharing with parallel sending
5. **Remote Control Commands**: Reserved SMS commands from authorized numbers (volume, ring, call)
6. **Security Features**: Phone number validation, SMS rate limiting, audit logging

## Target Users
Elderly users who need quick access to emergency contacts during phone calls or in emergency situations.

## Application ID
- Production: org.superemergency.dialer
- Debug: org.superemergency.dialer.debug

## Version Information
- Current Version: 1.2.1
- Version Code: 52

## Build Variants
- core: Core variant
- foss: FOSS variant for F-Droid
- gplay: Google Play variant

## Origin
Based on Fossify Phone (formerly Simple Mobile Tools Phone), an open-source privacy-focused phone app.
