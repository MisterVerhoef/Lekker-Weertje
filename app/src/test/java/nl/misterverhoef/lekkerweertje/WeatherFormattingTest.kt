package nl.misterverhoef.lekkerweertje
import org.junit.Assert.assertEquals
import org.junit.Test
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
  assertEquals("1 dagen geleden · mogelijk verouderd", formatDataAge(now - 24 * 3_600_000L, now))
  assertEquals("zojuist", formatDataAge(now + 10_000L, now))
 }
 @Test fun temperatureFormattingRoundsAndConverts() {
  assertEquals("12°C",formatTemp(12.4,TemperatureUnit.Celsius));assertEquals("54°F",formatTemp(12.4,TemperatureUnit.Fahrenheit))
  assertEquals("32°F",formatTemp(0.0,TemperatureUnit.Fahrenheit));assertEquals("-1°C",formatTemp(-0.6,TemperatureUnit.Celsius))
 }
 @Test fun windFormattingConvertsUnits() {
  assertEquals("36 km/u",formatWind(36.0,WindUnit.Kmh));assertEquals("10.0 m/s",formatWind(36.0,WindUnit.Ms));assertEquals("22.4 mph",formatWind(36.0,WindUnit.Mph))
 }
 @Test fun compassDirectionRoundsToEightPoints() {
  assertEquals("N",windDir(0));assertEquals("NO",windDir(45));assertEquals("O",windDir(90));assertEquals("Z",windDir(180));assertEquals("W",windDir(270));assertEquals("N",windDir(359));assertEquals("N",windDir(360));assertEquals("NO",windDir(405));assertEquals("NW",windDir(-23));assertEquals("N",windDir(-1))
 }
 @Test fun modelWindFormattingIncludesDirectionAndHandlesMissingValues() {
  assertEquals("36 km/u · NO",formatModelWind(36.0,45,WindUnit.Kmh))
  assertEquals("10.0 m/s · Z",formatModelWind(36.0,180,WindUnit.Ms))
  assertEquals("22.4 mph",formatModelWind(36.0,null,WindUnit.Mph))
  assertEquals(null,formatModelWind(null,90,WindUnit.Kmh))
  assertEquals(null,formatModelWind(Double.NaN,90,WindUnit.Kmh))
 }
 @Test fun weatherCodesHaveLabelsAndIcons() {
  assertEquals("Helder",wmoText(0));assertEquals("Motregen",wmoText(53));assertEquals("Regenbuien",wmoText(81));assertEquals("Onweer",wmoText(99));assertEquals("Weer",wmoText(null))
  assertEquals("☀️",wmoEmoji(0));assertEquals("🌧️",wmoEmoji(65));assertEquals("⛈️",wmoEmoji(95));assertEquals("🌡️",wmoEmoji(null))
 }
}
