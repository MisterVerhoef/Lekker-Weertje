package nl.misterverhoef.lekkerweertje.data.locations
import retrofit2.http.GET
import retrofit2.http.Query
interface GeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 8,
        @Query("language") language: String = "nl",
        @Query("format") format: String = "json"
    ): GeocodingResponse
}
