package nl.misterverhoef.lekkerweertje.ui.weather
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import nl.misterverhoef.lekkerweertje.data.weather.ForecastResponse
import nl.misterverhoef.lekkerweertje.data.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
data class ModelForecast(val id:String,val title:String,val description:String,val forecast:ForecastResponse?=null,val error:String?=null)
data class WeatherUiState(val loading:Boolean=true,val forecast:ForecastResponse?=null,val error:String?=null,val locationLabel:String="Utrecht, NL",val modelsLoading:Boolean=false,val models:List<ModelForecast> = emptyList())
class WeatherViewModel : ViewModel() {
 private val repository=WeatherRepository()
 private val _state=MutableStateFlow(WeatherUiState())
 val state:StateFlow<WeatherUiState> = _state.asStateFlow()
 private var latitude=52.0907
 private var longitude=5.1214
 private val modelCatalog=listOf(
  Triple("knmi_harmonie_arome_netherlands","KNMI HARMONIE","Nederland · hoge resolutie"),
  Triple("icon_eu","DWD ICON-EU","Europees regionaal model"),
  Triple("ecmwf_ifs025","ECMWF IFS","Europees weermodel · 0,25°")
 )
 fun refresh(latitude:Double=this.latitude,longitude:Double=this.longitude,label:String=_state.value.locationLabel) {
  this.latitude=latitude; this.longitude=longitude
  viewModelScope.launch {
   _state.value=_state.value.copy(loading=true,error=null,locationLabel=label,modelsLoading=true)
   val modelJobs=modelCatalog.map { (id,title,description) -> async {
    try { ModelForecast(id,title,description,repository.loadModel(latitude,longitude,id)) }
    catch(e:CancellationException){ throw e }
    catch(e:Exception){ ModelForecast(id,title,description,error=e.localizedMessage ?: "Model niet beschikbaar") }
   } }
   try { val result=repository.load(latitude,longitude); _state.value=_state.value.copy(loading=false,forecast=result,error=null) }
   catch(e:CancellationException){throw e}
   catch(e:Exception){_state.value=_state.value.copy(loading=false,error=e.localizedMessage ?: "Verbinding maken is niet gelukt.")}
   _state.value=_state.value.copy(modelsLoading=false,models=modelJobs.awaitAll())
  }
 }
}
