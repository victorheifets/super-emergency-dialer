# Hilt Compatibility Report

## Issue Summary
The request was to downgrade Hilt from 2.52 to 2.48, but this creates compatibility issues with the current project setup.

## Root Cause
The project uses Kotlin 2.1.0, which produces Kotlin metadata version 2.2.0. However:
- Hilt 2.48 only supports Kotlin metadata up to version 2.0.0
- Hilt 2.51.1 only supports Kotlin metadata up to version 2.1.0
- Hilt 2.52 only supports Kotlin metadata up to version 2.1.0
- Hilt 2.53 only supports Kotlin metadata up to version 2.1.0

## Dependencies Requiring Newer Kotlin
- `fossify-commons:5.0.2` - compiled with Kotlin 2.2.0 metadata
- `kotlinx-serialization:1.9.0` - compiled with Kotlin 2.2.0 metadata

## Attempted Solutions
1. **Downgrade to Hilt 2.48**: Failed due to metadata incompatibility
2. **Downgrade Kotlin to 2.0.21**: Failed due to dependency metadata incompatibility
3. **Downgrade Kotlin to 1.9.25**: Failed due to missing commons versions
4. **Upgrade to Hilt 2.53**: Still failed due to metadata incompatibility

## Current Status
The project currently uses Hilt 2.52 which is the most stable version that works with the current dependency set, but it still has metadata version compatibility issues with Kotlin 2.1.0.

## Recommendations
1. **Wait for Hilt 2.54**: A future Hilt release should support Kotlin 2.1.0+ metadata
2. **Downgrade entire ecosystem**: Downgrade Kotlin, KSP, and all dependencies to compatible versions
3. **Remove Hilt dependency**: Temporarily disable Hilt and use manual DI if absolutely necessary
4. **Keep current setup**: Accept that Hilt 2.52 is the best available option for now

## Build Errors
```
error: [Hilt] Provided Metadata instance has version 2.2.0, while maximum supported version is 2.1.0. 
To support newer versions, update the kotlinx-metadata-jvm library.
```

This indicates that Hilt's internal kotlinx-metadata-jvm library needs to be updated to support Kotlin 2.1.0+ metadata.