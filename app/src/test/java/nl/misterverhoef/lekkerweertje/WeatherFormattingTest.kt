package nl.misterverhoef.lekkerweertje
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
class WeatherFormattingTest {
 @Test fun relativeDataAgeFormattingHandlesBoundariesAndFutureTimestamps() {
  val now = 1_000_000_000L
  assertEquals("leeftijd onbekend", formatDataAge(null, now))
  assertEquals("zojuist", formatDataAge(now, now))
  assertEquals("zojuist", formatDataAge(now - 59_999L, now))
  assertEquals("1 min geleden", formatDataAge(now - 60_000L, now))
  assertEquals("59 min geleden", formatDataAge(now - 3_599_999L, now))
  assertEquals("1 uur geleden", formatDataAge(now - 3_600_000L, now))
  assertEquals("11 uur geleden", formatDataAge(now - 11 * 3_600_000L, now))
  assertEquals("12 uur geleden · mogelijk verouderd", formatDataAge(now - 12 * 3_600_000L, now))
  assertEquals("1 dag geleden · mogelijk verouderd", formatDataAge(now - 24 * 3_600_000L, now))
  assertEquals("2 dagen geleden · mogelijk verouderd", formatDataAge(now - 48 * 3_600_000L, now))
  assertEquals("zojuist", formatDataAge(now + 10_000L, now))
 }
 @Test fun relativeDataAgeHandlesExtremeTimestampOverflowSafely() {
  assertEquals("${Long.MAX_VALUE / 86_400_000L} dagen geleden · mogelijk verouderd", formatDataAge(Long.MIN_VALUE, Long.MAX_VALUE))
  assertEquals("zojuist", formatDataAge(Long.MAX_VALUE, Long.MIN_VALUE))
  assertEquals("zojuist", formatDataAge(Long.MIN_VALUE, Long.MIN_VALUE))
 }
 @Test fun temperatureFormattingRoundsAndConverts() {
  assertEquals("12°C",formatTemp(12.4,TemperatureUnit.Celsius));assertEquals("54°F",formatTemp(12.4,TemperatureUnit.Fahrenheit))
  assertEquals("32°F",formatTemp(0.0,TemperatureUnit.Fahrenheit));assertEquals("-1°C",formatTemp(-0.6,TemperatureUnit.Celsius))
 }
 @Test fun invalidTemperaturesAreNotRenderedAsZeroOrOverflow() {
  assertEquals("—", formatTemp(Double.NaN, TemperatureUnit.Celsius))
  assertEquals("—", formatTemp(Double.POSITIVE_INFINITY, TemperatureUnit.Fahrenheit))
  assertEquals("—", formatTemp(Double.MAX_VALUE, TemperatureUnit.Fahrenheit))
  assertEquals("—", formatTemp(101.0, TemperatureUnit.Celsius))
  assertEquals("—", formatTemp(-101.0, TemperatureUnit.Fahrenheit))
  assertEquals("100°C", formatTemp(100.0, TemperatureUnit.Celsius))
  assertEquals("212°F", formatTemp(100.0, TemperatureUnit.Fahrenheit))
 }

 @Test fun plausibleTemperatureBoundsAreInclusiveAndRejectNonFiniteValues() {
  assertEquals(true, isPlausibleTemperature(-100.0))
  assertEquals(true, isPlausibleTemperature(100.0))
  assertEquals(false, isPlausibleTemperature(-100.01))
  assertEquals(false, isPlausibleTemperature(100.01))
  assertEquals(false, isPlausibleTemperature(Double.NaN))
  assertEquals(false, isPlausibleTemperature(Double.NEGATIVE_INFINITY))
 }
 @Test fun beaufortUsesOfficialKmhBandsAndTheirLowerBoundaries() {
  assertEquals(0, beaufort(0.0)); assertEquals(0, beaufort(0.99))
  assertEquals(1, beaufort(1.0)); assertEquals(1, beaufort(5.99)); assertEquals(2, beaufort(6.0))
  assertEquals(2, beaufort(11.99)); assertEquals(3, beaufort(12.0))
  assertEquals(3, beaufort(19.99)); assertEquals(4, beaufort(20.0))
  assertEquals(4, beaufort(28.99)); assertEquals(5, beaufort(29.0))
  assertEquals(5, beaufort(38.99)); assertEquals(6, beaufort(39.0))
  assertEquals(6, beaufort(49.99)); assertEquals(7, beaufort(50.0))
  assertEquals(7, beaufort(61.99)); assertEquals(8, beaufort(62.0))
  assertEquals(8, beaufort(74.99)); assertEquals(9, beaufort(75.0))
  assertEquals(9, beaufort(88.99)); assertEquals(10, beaufort(89.0))
  assertEquals(10, beaufort(102.99)); assertEquals(11, beaufort(103.0))
  assertEquals(11, beaufort(117.99)); assertEquals(12, beaufort(118.0))
 }
 @Test fun windFormattingConvertsUnits() {
  assertEquals("Bft 5",formatWind(36.0,WindUnit.Beaufort));assertEquals("36 km/u",formatWind(36.0,WindUnit.Kmh));assertEquals("10.0 m/s",formatWind(36.0,WindUnit.Ms));assertEquals("22.4 mph",formatWind(36.0,WindUnit.Mph))
 }
 @Test fun plausibleWindSpeedBoundsAreInclusiveAndRejectNonFiniteValues() {
  assertEquals(true, isPlausibleWindSpeedKmh(0.0))
  assertEquals(true, isPlausibleWindSpeedKmh(MAX_PLAUSIBLE_WIND_SPEED_KMH))
  assertEquals(false, isPlausibleWindSpeedKmh(-0.01))
  assertEquals(false, isPlausibleWindSpeedKmh(MAX_PLAUSIBLE_WIND_SPEED_KMH + 0.01))
  assertEquals(false, isPlausibleWindSpeedKmh(Double.NaN))
  assertEquals(false, isPlausibleWindSpeedKmh(Double.POSITIVE_INFINITY))
  assertEquals("500 km/u", formatWind(MAX_PLAUSIBLE_WIND_SPEED_KMH, WindUnit.Kmh))
  assertEquals("—", formatWind(MAX_PLAUSIBLE_WIND_SPEED_KMH + 0.01, WindUnit.Kmh))
  assertEquals(null, formatModelWind(MAX_PLAUSIBLE_WIND_SPEED_KMH + 0.01, 180, WindUnit.Kmh))
 }
 @Test fun windFormattingNormalizesNegativeZeroForAllUnits() {
  assertEquals("0 km/u", formatWind(-0.0, WindUnit.Kmh))
  assertEquals("0.0 m/s", formatWind(-0.0, WindUnit.Ms))
  assertEquals("0.0 mph", formatWind(-0.0, WindUnit.Mph))
  assertEquals("0.0 m/s · N", formatModelWind(-0.0, 0, WindUnit.Ms))
 }
 @Test fun invalidWindSpeedsDisplayAsMissing() {
  assertEquals("—", formatWind(-1.0, WindUnit.Kmh))
  assertEquals("—", formatWind(Double.NaN, WindUnit.Ms))
  assertEquals("—", formatWind(Double.POSITIVE_INFINITY, WindUnit.Mph))
  assertEquals(null, formatModelWind(-0.5, 180, WindUnit.Beaufort))
 }
 @Test fun compassDirectionRoundsToSixteenPointsAndNormalizesAngles() {
  assertEquals("N", windDir(0))
  assertEquals("NNO", windDir(22))
  assertEquals("NO", windDir(45))
  assertEquals("ONO", windDir(67))
  assertEquals("O", windDir(90))
  assertEquals("OZO", windDir(112))
  assertEquals("ZO", windDir(135))
  assertEquals("ZZO", windDir(157))
  assertEquals("Z", windDir(180))
  assertEquals("ZZW", windDir(202))
  assertEquals("ZW", windDir(225))
  assertEquals("WZW", windDir(247))
  assertEquals("W", windDir(270))
  assertEquals("WNW", windDir(292))
  assertEquals("NW", windDir(315))
  assertEquals("NNW", windDir(337))
  assertEquals("N", windDir(359))
  assertEquals("N", windDir(360))
  assertEquals("NO", windDir(405))
  assertEquals("NNW", windDir(-23))
  assertEquals("N", windDir(-1))
  assertEquals("N", windDir(11))
  assertEquals("NNO", windDir(12))
 }
 @Test fun windDirectionDisplayAcceptsOnlyApiRangeAndTreats360AsNorth() {
  assertEquals("N", formatWindDirection(0))
  assertEquals("N", formatWindDirection(360))
  assertEquals("NO", formatWindDirection(45))
  assertEquals("—", formatWindDirection(null))
  assertEquals("—", formatWindDirection(-1))
  assertEquals("—", formatWindDirection(361))
 }

 @Test fun modelWindFormattingIncludesOnlyValidDirections() {
  assertEquals("Bft 5 · NO",formatModelWind(36.0,45,WindUnit.Beaufort))
  assertEquals("36 km/u · NO",formatModelWind(36.0,45,WindUnit.Kmh))
  assertEquals("10.0 m/s · Z",formatModelWind(36.0,180,WindUnit.Ms))
  assertEquals("22.4 mph",formatModelWind(36.0,null,WindUnit.Mph))
  assertEquals("36 km/u",formatModelWind(36.0,-1,WindUnit.Kmh))
  assertEquals("36 km/u",formatModelWind(36.0,361,WindUnit.Kmh))
  assertEquals(null,formatModelWind(null,90,WindUnit.Kmh))
  assertEquals(null,formatModelWind(Double.NaN,90,WindUnit.Kmh))
 }
 @Test fun precipitationProbabilityFormattingAcceptsOnlyValuesWithinZeroAndHundred() {
  assertEquals("0%", formatPrecipitationProbability(0))
  assertEquals("42%", formatPrecipitationProbability(42))
  assertEquals("100%", formatPrecipitationProbability(100))
  assertEquals("—", formatPrecipitationProbability(null))
  assertEquals("—", formatPrecipitationProbability(-1))
  assertEquals("—", formatPrecipitationProbability(101))
 }
 @Test fun relativeHumidityFormattingAcceptsOnlyValuesWithinZeroAndHundred() {
  assertEquals("0%", formatRelativeHumidity(0))
  assertEquals("48%", formatRelativeHumidity(48))
  assertEquals("100%", formatRelativeHumidity(100))
  assertEquals("—", formatRelativeHumidity(null))
  assertEquals("—", formatRelativeHumidity(-1))
  assertEquals("—", formatRelativeHumidity(101))
 }
 @Test fun weatherCodesHaveLabelsAndIcons() {
  assertEquals("Helder",wmoText(0));assertEquals("Motregen",wmoText(53));assertEquals("Regenbuien",wmoText(81));assertEquals("Onweer",wmoText(99));assertEquals("Weer",wmoText(null))
  assertEquals("☀️",wmoEmoji(0));assertEquals("🌧️",wmoEmoji(65));assertEquals("⛈️",wmoEmoji(95));assertEquals("🌡️",wmoEmoji(null))
 }
 @Test fun weatherCodeValidationAcceptsOnlyDefinedWmoCodes() {
  assertTrue(isValidWmoWeatherCode(0))
  assertTrue(isValidWmoWeatherCode(48))
  assertTrue(isValidWmoWeatherCode(67))
  assertTrue(isValidWmoWeatherCode(99))
  assertFalse(isValidWmoWeatherCode(4))
  assertFalse(isValidWmoWeatherCode(50))
  assertFalse(isValidWmoWeatherCode(87))
  assertFalse(isValidWmoWeatherCode(100))
  assertEquals("Weer", wmoText(4))
  assertEquals("🌡️", wmoEmoji(4))
 }

 @Test fun decimalWindFormattingUsesAndRestoresTheDeviceLocale() {
  val previousLocale = java.util.Locale.getDefault()
  try {
   java.util.Locale.setDefault(java.util.Locale.GERMANY)
   assertEquals("10,0 m/s", formatWind(36.0, WindUnit.Ms))
   assertEquals("22,4 mph", formatWind(36.0, WindUnit.Mph))
  } finally {
   java.util.Locale.setDefault(previousLocale)
  }
 }


 @Test fun compassSectorTransitionsCoverAllSixteenBoundaries() {
  val transitions = listOf(
   12 to "NNO", 34 to "NO", 57 to "ONO", 79 to "O",
   102 to "OZO", 124 to "ZO", 147 to "ZZO", 169 to "Z",
   192 to "ZZW", 214 to "ZW", 237 to "WZW", 259 to "W",
   282 to "WNW", 304 to "NW", 327 to "NNW", 349 to "N"
  )
  transitions.forEach { (degree, expected) ->
   assertEquals("at $degree degrees", expected, windDir(degree))
  }
 }

 @Test fun compassSectorTransitionsKeepThePreviousDirectionBeforeEachBoundary() {
  val transitions = listOf(
   12 to "N", 34 to "NNO", 57 to "NO", 79 to "ONO",
   102 to "O", 124 to "OZO", 147 to "ZO", 169 to "ZZO",
   192 to "Z", 214 to "ZZW", 237 to "ZW", 259 to "WZW",
   282 to "W", 304 to "WNW", 327 to "NW", 349 to "NNW"
  )
  transitions.forEach { (boundary, expected) ->
   assertEquals("before $boundary degrees", expected, windDir(boundary - 1))
  }
 }

 @Test fun compassDirectionIsInvariantUnderFullTurnsAndNegativeWraparound() {
  listOf(-720, -360, 0, 360, 720).forEach { assertEquals("N", windDir(it)) }
  listOf(-315, 45, 405, 765).forEach { assertEquals("NO", windDir(it)) }
  listOf(-90, 270, 630).forEach { assertEquals("W", windDir(it)) }
 }


 @Test fun everySupportedWmoCodeHasAnExplicitLabelAndIcon() {
  val supported = listOf(
   0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67,
   71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99
  )
  supported.forEach { code ->
   assertTrue("WMO $code should be valid", isValidWmoWeatherCode(code))
   assertTrue("WMO $code needs a specific label", wmoText(code) != "Weer")
   assertTrue("WMO $code needs a specific icon", wmoEmoji(code) != "🌡️")
  }
 }

 @Test fun unsupportedWmoCodesUseNeutralFallbacks() {
  val unsupported = (-5..105).filterNot {
   it in listOf(
    0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67,
    71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99
   )
  }
  unsupported.forEach { code ->
   assertFalse("WMO $code must not be accepted", isValidWmoWeatherCode(code))
   assertEquals("Weer", wmoText(code))
   assertEquals("🌡️", wmoEmoji(code))
  }
 }

 @Test fun supportedWmoCodeCatalogMatchesTheExpectedApiSet() {
  val expected = setOf(
   0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67,
   71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99
  )
  val accepted = (-1..100).filter(::isValidWmoWeatherCode).toSet()
  assertEquals(expected, accepted)
 }


 @Test fun everyWmoLabelGroupMapsToItsExpectedDutchDescription() {
  val labels = mapOf(
   0 to "Helder", 1 to "Overwegend helder", 2 to "Half bewolkt", 3 to "Bewolkt",
   45 to "Mist", 48 to "Mist", 51 to "Motregen", 53 to "Motregen", 55 to "Motregen",
   56 to "IJzelmotregen", 57 to "IJzelmotregen", 61 to "Regen", 63 to "Regen", 65 to "Regen",
   66 to "IJzel", 67 to "IJzel", 71 to "Sneeuw", 73 to "Sneeuw", 75 to "Sneeuw", 77 to "Sneeuw",
   80 to "Regenbuien", 81 to "Regenbuien", 82 to "Regenbuien", 85 to "Sneeuwbuien", 86 to "Sneeuwbuien",
   95 to "Onweer", 96 to "Onweer", 99 to "Onweer"
  )
  labels.forEach { (code, expected) -> assertEquals("WMO $code", expected, wmoText(code)) }
 }

 @Test fun everyWmoCodeGroupUsesItsExpectedWeatherIcon() {
  val icons = mapOf(
   "☀️" to listOf(0), "🌤️" to listOf(1, 2), "☁️" to listOf(3), "🌫️" to listOf(45, 48),
   "🌦️" to listOf(51, 53, 55, 56, 57), "🌧️" to listOf(61, 63, 65, 66, 67, 80, 81, 82),
   "🌨️" to listOf(71, 73, 75, 77, 85, 86), "⛈️" to listOf(95, 96, 99)
  )
  icons.forEach { (expected, codes) -> codes.forEach { assertEquals("WMO $it", expected, wmoEmoji(it)) } }
 }

 @Test fun nullableAndExtremeWmoInputsAlwaysUseNeutralFallback() {
  listOf(null, Int.MIN_VALUE, -1, 4, 50, 87, 100, Int.MAX_VALUE).forEach { code ->
   assertEquals("Weer", wmoText(code))
   assertEquals("🌡️", wmoEmoji(code))
  }
 }

 @Test fun validWmoCodesNeverProduceNeutralFallbacks() {
  val valid = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
  valid.forEach {
   assertTrue("WMO $it unexpectedly has generic label", wmoText(it) != "Weer")
   assertTrue("WMO $it unexpectedly has generic icon", wmoEmoji(it) != "🌡️")
  }
 }


 @Test fun temperatureFormattingRoundsHalfValuesConsistently() {
  assertEquals("13°C", formatTemp(12.5, TemperatureUnit.Celsius))
  assertEquals("0°C", formatTemp(-0.5, TemperatureUnit.Celsius))
  assertEquals("-12°C", formatTemp(-12.5, TemperatureUnit.Celsius))
  assertEquals("33°F", formatTemp(0.5, TemperatureUnit.Fahrenheit))
  assertEquals("31°F", formatTemp(-0.5, TemperatureUnit.Fahrenheit))
 }

 @Test fun fahrenheitConversionUsesCelsiusInputAndExpectedReferencePoints() {
  assertEquals("32°F", formatTemp(0.0, TemperatureUnit.Fahrenheit))
  assertEquals("50°F", formatTemp(10.0, TemperatureUnit.Fahrenheit))
  assertEquals("68°F", formatTemp(20.0, TemperatureUnit.Fahrenheit))
  assertEquals("86°F", formatTemp(30.0, TemperatureUnit.Fahrenheit))
  assertEquals("-40°F", formatTemp(-40.0, TemperatureUnit.Fahrenheit))
 }

 @Test fun temperatureFormattingIncludesPlausibleInclusiveLimits() {
  assertEquals("-100°C", formatTemp(-100.0, TemperatureUnit.Celsius))
  assertEquals("100°C", formatTemp(100.0, TemperatureUnit.Celsius))
  assertEquals("-148°F", formatTemp(-100.0, TemperatureUnit.Fahrenheit))
  assertEquals("212°F", formatTemp(100.0, TemperatureUnit.Fahrenheit))
 }

 @Test fun temperatureFormattingDoesNotLeakNegativeZero() {
  assertEquals("0°C", formatTemp(-0.0, TemperatureUnit.Celsius))
  assertEquals("32°F", formatTemp(-0.0, TemperatureUnit.Fahrenheit))
 }

 @Test fun windConversionsMatchKnownReferenceSpeeds() {
  assertEquals("36 km/u", formatWind(36.0, WindUnit.Kmh))
  assertEquals("10.0 m/s", formatWind(36.0, WindUnit.Ms))
  assertEquals("22.4 mph", formatWind(36.0, WindUnit.Mph))
  assertEquals("Bft 5", formatWind(36.0, WindUnit.Beaufort))
 }

 @Test fun roundedWindDisplayChangesAtHalfUnitBoundaries() {
  assertEquals("1 km/u", formatWind(0.5, WindUnit.Kmh))
  assertEquals("0 km/u", formatWind(0.49, WindUnit.Kmh))
  assertEquals("1.0 m/s", formatWind(3.42, WindUnit.Ms))
  assertEquals("0.9 m/s", formatWind(3.24, WindUnit.Ms))
 }

 @Test fun maximumPlausibleWindSpeedFormatsAcrossAllUnits() {
  assertEquals("500 km/u", formatWind(500.0, WindUnit.Kmh))
  assertEquals("138.9 m/s", formatWind(500.0, WindUnit.Ms))
  assertEquals("310.7 mph", formatWind(500.0, WindUnit.Mph))
  assertEquals("Bft 12", formatWind(500.0, WindUnit.Beaufort))
  assertEquals("—", formatWind(500.01, WindUnit.Beaufort))
 }


 @Test fun precipitationProbabilityFormattingPreservesEveryValidPercentage() {
  (0..100).forEach { percent ->
   assertEquals("$percent%", formatPrecipitationProbability(percent))
  }
 }

 @Test fun relativeHumidityFormattingPreservesEveryValidPercentage() {
  (0..100).forEach { percent ->
   assertEquals("$percent%", formatRelativeHumidity(percent))
  }
 }

 @Test fun percentageFormattersRejectIntegerOverflowSentinels() {
  listOf(Int.MIN_VALUE, -1, 101, Int.MAX_VALUE).forEach { invalid ->
   assertEquals("—", formatPrecipitationProbability(invalid))
   assertEquals("—", formatRelativeHumidity(invalid))
  }
 }

 
 @Test fun everyIntegerCelsiusValueWithinSupportedRangeFormatsWithoutLoss() {
  (-100..100).forEach { celsius ->
   assertEquals("$celsius°C", formatTemp(celsius.toDouble(), TemperatureUnit.Celsius))
  }
 }

 @Test fun fahrenheitConversionIsMonotonicAcrossTheSupportedCelsiusRange() {
  var previous = Int.MIN_VALUE
  (-100..100).forEach { celsius ->
   val rendered = formatTemp(celsius.toDouble(), TemperatureUnit.Fahrenheit)
   val fahrenheit = rendered.removeSuffix("°F").toInt()
   assertTrue("Fahrenheit should not decrease at $celsius°C", fahrenheit >= previous)
   assertEquals(((celsius * 9.0 / 5.0) + 32.0).roundToInt(), fahrenheit)
   previous = fahrenheit
  }
 }

 @Test fun allNonFiniteTemperatureInputsRenderAsMissingForBothUnits() {
  listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { invalid ->
   assertEquals("—", formatTemp(invalid, TemperatureUnit.Celsius))
   assertEquals("—", formatTemp(invalid, TemperatureUnit.Fahrenheit))
  }
 }


 @Test fun windSpeedFormattingIsMonotonicAcrossEverySupportedIntegerKmh() {
  var previousKmh = -1
  var previousMs = -1.0
  var previousMph = -1.0
  var previousBeaufort = -1
  (0..500).forEach { kmh ->
   val kmhText = formatWind(kmh.toDouble(), WindUnit.Kmh).removeSuffix(" km/u").toInt()
   val msText = formatWind(kmh.toDouble(), WindUnit.Ms).removeSuffix(" m/s").replace(',', '.').toDouble()
   val mphText = formatWind(kmh.toDouble(), WindUnit.Mph).removeSuffix(" mph").replace(',', '.').toDouble()
   val bftText = formatWind(kmh.toDouble(), WindUnit.Beaufort).removePrefix("Bft ").toInt()
   assertTrue("km/h must not decrease at $kmh", kmhText >= previousKmh)
   assertTrue("m/s must not decrease at $kmh", msText >= previousMs)
   assertTrue("mph must not decrease at $kmh", mphText >= previousMph)
   assertTrue("Beaufort must not decrease at $kmh", bftText >= previousBeaufort)
   previousKmh = kmhText; previousMs = msText; previousMph = mphText; previousBeaufort = bftText
  }
 }

 @Test fun modelWindFormattingAcceptsEveryInclusiveSpeedAndRejectsOutsideRange() {
  (0..500).forEach { speed ->
   assertEquals("$speed km/u", formatModelWind(speed.toDouble(), null, WindUnit.Kmh))
  }
  assertEquals(null, formatModelWind(-0.001, null, WindUnit.Kmh))
  assertEquals(null, formatModelWind(500.001, null, WindUnit.Kmh))
  assertEquals(null, formatModelWind(Double.NEGATIVE_INFINITY, null, WindUnit.Kmh))
 }

 @Test fun beaufortWindFormattingUsesStableScaleAtAllOfficialThresholds() {
  val thresholds = listOf(1.0 to 1, 6.0 to 2, 12.0 to 3, 20.0 to 4, 29.0 to 5,
   39.0 to 6, 50.0 to 7, 62.0 to 8, 75.0 to 9, 89.0 to 10, 103.0 to 11, 118.0 to 12)
  thresholds.forEach { (kmh, expected) ->
   assertEquals("at $kmh km/h", "Bft $expected", formatWind(kmh, WindUnit.Beaufort))
   if (kmh > 0) assertEquals("below $kmh km/h", "Bft ${expected - 1}", formatWind(kmh - 0.001, WindUnit.Beaufort))
  }
 }

}
