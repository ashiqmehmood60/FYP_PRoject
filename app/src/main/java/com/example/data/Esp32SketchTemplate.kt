package com.example.data

object Esp32SketchTemplate {

    fun generateSketch(deviceKey: String = "YOUR_SECRET_DEVICE_KEY"): String {
        val safeKey = deviceKey.ifBlank { "YOUR_SECRET_DEVICE_KEY" }
        return """
/*
 * Smart Automated Agriculture Control System - ESP32 Firmware
 * Features:
 *  - Reads soil moisture (ADC), air temperature & humidity (DHT22)
 *  - Runs AUTOMATIC pump logic locally (works even with NO Wi-Fi!)
 *  - Saves latest mode & thresholds to ESP32 flash memory (Preferences)
 *  - Sends readings every 5 seconds to POST /api/device/readings
 *  - Safe fallback: if the soil sensor fails, runs a daily schedule
 *    (06:30 & 18:00) with a strict max run time (90 seconds)
 */

#include <WiFi.h>
#include <HTTPClient.h>
#include <ArduinoJson.h>
#include <Preferences.h>
#include <DHT.h>
#include <time.h>

// ---- 1. Wi-Fi & Server Settings ----
const char* WIFI_SSID     = "YOUR_WIFI_NAME";
const char* WIFI_PASSWORD = "YOUR_WIFI_PASSWORD";
const char* API_URL       = "https://your-server.example.com/api/device/readings";
const char* DEVICE_KEY    = "$safeKey";

// ---- 2. Hardware Pins ----
const int SOIL_PIN   = 34;     // Capacitive soil moisture sensor (analog)
const int PUMP_PIN   = 26;     // Relay module controlling water pump
const int DHT_PIN    = 4;      // DHT22 air temp & humidity sensor
const bool RELAY_ACTIVE_LOW = true; // Set false if relay turns ON with HIGH

// Calibrate with your probe in air (dry) and cup of water (wet)
const int SOIL_DRY_ADC = 3100;
const int SOIL_WET_ADC = 1350;

// ---- 3. Timing & Safety Limits ----
const unsigned long SEND_INTERVAL_MS    = 5000;   // Send every 5 seconds
const unsigned long FALLBACK_MAX_RUN_MS = 90000;  // Max 90s per fallback run
const int FALLBACK_MORNING_HOUR = 6;
const int FALLBACK_MORNING_MIN  = 30;
const int FALLBACK_EVENING_HOUR = 18;
const int FALLBACK_EVENING_MIN  = 0;

// ---- 4. State (persisted offline in flash) ----
DHT dht(DHT_PIN, DHT22);
Preferences prefs;

String controlMode   = "AUTO"; // "AUTO" or "MANUAL"
bool manualPumpOn    = false;
int startThreshold   = 35;     // Start watering below X%
int stopThreshold    = 65;     // Stop watering above Y%

bool pumpOn          = false;
bool sensorOk        = true;
int soilMoisturePct  = 0;
float airTempC       = 0.0;
int airHumidityPct   = 0;

unsigned long lastSendMs         = 0;
unsigned long fallbackStartMs    = 0;
bool fallbackRunning             = false;
int lastMorningDay               = -1;
int lastEveningDay               = -1;
unsigned long offlineElapsedSec  = 0;

void setPump(bool on) {
  pumpOn = on;
  int level = RELAY_ACTIVE_LOW ? (on ? LOW : HIGH) : (on ? HIGH : LOW);
  digitalWrite(PUMP_PIN, level);
}

void saveSettings() {
  prefs.begin("smartfarm", false);
  prefs.putString("mode", controlMode);
  prefs.putBool("manualOn", manualPumpOn);
  prefs.putInt("startT", startThreshold);
  prefs.putInt("stopT", stopThreshold);
  prefs.end();
}

void loadSettings() {
  prefs.begin("smartfarm", true);
  controlMode    = prefs.getString("mode", "AUTO");
  manualPumpOn   = prefs.getBool("manualOn", false);
  startThreshold = prefs.getInt("startT", 35);
  stopThreshold  = prefs.getInt("stopT", 65);
  prefs.end();
  if (startThreshold >= stopThreshold) {
    startThreshold = 35;
    stopThreshold  = 65;
  }
}

void readSensors() {
  int raw = analogRead(SOIL_PIN);
  // Detect disconnected or shorted soil sensor
  if (raw < 100 || raw > 4050) {
    sensorOk = false;
  } else {
    sensorOk = true;
    int pct = map(raw, SOIL_DRY_ADC, SOIL_WET_ADC, 0, 100);
    soilMoisturePct = constrain(pct, 0, 100);
  }

  float t = dht.readTemperature();
  float h = dht.readHumidity();
  if (!isnan(t) && t >= -20 && t <= 70) airTempC = t;
  if (!isnan(h) && h >= 0 && h <= 100)   airHumidityPct = (int)round(h);
}

void runFallbackDailySchedule() {
  struct tm timeinfo;
  bool hasClock = getLocalTime(&timeinfo, 10);

  if (fallbackRunning) {
    // Hard safety cap so the pump never floods when sensor fails
    if (millis() - fallbackStartMs >= FALLBACK_MAX_RUN_MS) {
      fallbackRunning = false;
      setPump(false);
    }
    return;
  }

  if (hasClock) {
    bool isMorning = (timeinfo.tm_hour == FALLBACK_MORNING_HOUR &&
                      timeinfo.tm_min  == FALLBACK_MORNING_MIN &&
                      timeinfo.tm_yday != lastMorningDay);
    bool isEvening = (timeinfo.tm_hour == FALLBACK_EVENING_HOUR &&
                      timeinfo.tm_min  == FALLBACK_EVENING_MIN &&
                      timeinfo.tm_yday != lastEveningDay);
    if (isMorning) {
      lastMorningDay = timeinfo.tm_yday;
      fallbackRunning = true;
      fallbackStartMs = millis();
      setPump(true);
    } else if (isEvening) {
      lastEveningDay = timeinfo.tm_yday;
      fallbackRunning = true;
      fallbackStartMs = millis();
      setPump(true);
    }
  } else {
    // Offline fallback with no NTP clock: water once every 12h
    if (offlineElapsedSec >= 43200UL) {
      offlineElapsedSec = 0;
      fallbackRunning = true;
      fallbackStartMs = millis();
      setPump(true);
    }
  }
}

void runLocalPumpLogic() {
  if (controlMode == "MANUAL") {
    fallbackRunning = false;
    setPump(manualPumpOn);
    return;
  }

  // AUTO mode runs completely offline on the ESP32
  if (!sensorOk) {
    runFallbackDailySchedule();
    return;
  }

  fallbackRunning = false;
  if (!pumpOn && soilMoisturePct < startThreshold) {
    setPump(true);
  } else if (pumpOn && soilMoisturePct > stopThreshold) {
    setPump(false);
  }
}

void sendReadingToServer() {
  if (WiFi.status() != WL_CONNECTED) return;

  HTTPClient http;
  http.begin(API_URL);
  http.addHeader("Content-Type", "application/json");
  http.setTimeout(3500);

  StaticJsonDocument<256> req;
  req["deviceKey"]    = DEVICE_KEY;
  req["soilMoisture"] = soilMoisturePct;
  req["temperature"]  = round(airTempC * 10.0) / 10.0;
  req["humidity"]     = airHumidityPct;
  req["pumpOn"]       = pumpOn;
  req["sensorOk"]     = sensorOk;

  String body;
  serializeJson(req, body);

  int code = http.POST(body);
  if (code == 200) {
    StaticJsonDocument<256> res;
    if (deserializeJson(res, http.getString()) == DeserializationError::Ok) {
      String newMode  = res["mode"] | controlMode;
      bool newManual  = res["manualPumpOn"] | manualPumpOn;
      int newStart    = res["startThreshold"] | startThreshold;
      int newStop     = res["stopThreshold"] | stopThreshold;

      if (newStart < newStop && newStart >= 5 && newStop <= 95) {
        controlMode    = newMode;
        manualPumpOn   = newManual;
        startThreshold = newStart;
        stopThreshold  = newStop;
        saveSettings();
      }
    }
  }
  http.end();
}

void setup() {
  Serial.begin(115200);
  pinMode(PUMP_PIN, OUTPUT);
  setPump(false);
  dht.begin();
  loadSettings();

  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  unsigned long startAttempt = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - startAttempt < 8000) {
    delay(250);
  }
  configTime(0, 0, "pool.ntp.org", "time.nist.gov");
}

void loop() {
  unsigned long now = millis();
  if (now - lastSendMs >= SEND_INTERVAL_MS) {
    lastSendMs = now;
    offlineElapsedSec += (SEND_INTERVAL_MS / 1000UL);

    readSensors();
    runLocalPumpLogic();   // Always runs locally, even offline!
    sendReadingToServer(); // Syncs reading & receives new settings
  }

  // Keep Wi-Fi reconnecting gently in background without blocking pump logic
  if (WiFi.status() != WL_CONNECTED && (now % 30000UL) < 200) {
    WiFi.reconnect();
  }
}
""".trimIndent()
    }

    fun apiExampleJson(deviceKey: String = "sf_your_secret_key"): String = """
POST /api/device/readings
Content-Type: application/json

Request:
{
  "deviceKey": "${deviceKey.ifBlank { "sf_your_secret_key" }}",
  "soilMoisture": 42,
  "temperature": 26.8,
  "humidity": 61,
  "pumpOn": false,
  "sensorOk": true
}

Response (200 OK):
{
  "mode": "AUTO",
  "manualPumpOn": false,
  "startThreshold": 35,
  "stopThreshold": 65
}
""".trimIndent()
}
