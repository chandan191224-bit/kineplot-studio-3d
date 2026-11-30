@echo off
cd /d "%~dp0"
echo Connect your Android phone to the same Wi-Fi as this laptop.
echo Open the Phone URL below in Chrome on your phone (tip: tap "Add to Home screen" to test it as a full-screen Android app!).
node serve.mjs --lan
pause
