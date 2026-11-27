package com.aulasandroid.mobiledialoga.data.remote

import android.util.Log
import com.aulasandroid.mobiledialoga.data.ApiRotas
import okhttp3.OkHttpClient
import okhttp3.Interceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class RetrofitFactory {
    private val loggingInterceptor = Interceptor { chain ->
        val request = chain.request()
        Log.d("API_REQUEST", "--> ${request.method} ${request.url}")
        try {
            val response = chain.proceed(request)
            Log.d("API_RESPONSE", "<-- ${response.code} ${request.url}")
            response
        } catch (e: Exception) {
            Log.e("API_ERROR", "<-- FAILED ${request.url}: ${e.message}", e)
            throw e
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(ApiRotas.BASE_URL + "/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    fun getAuthService(): AuthService = retrofit.create(AuthService::class.java)
    fun getEspecialidadeService(): EspecialidadeService = retrofit.create(EspecialidadeService::class.java)
    fun getPacienteService(): PacienteService = retrofit.create(PacienteService::class.java)
    fun getProfissionalService(): ProfissionalService = retrofit.create(ProfissionalService::class.java)
    fun getTarefaService(): TarefaService = retrofit.create(TarefaService::class.java)
    fun getConsultaService(): ConsultaService = retrofit.create(ConsultaService::class.java)
    fun getTratamentoService(): TratamentoService = retrofit.create(TratamentoService::class.java)
    fun getNotificacaoService(): NotificacaoService = retrofit.create(NotificacaoService::class.java)
    fun getPreferenciaNotificacaoService(): PreferenciaNotificacaoService = retrofit.create(PreferenciaNotificacaoService::class.java)
    fun getRegistroHumorService(): RegistroHumorService = retrofit.create(RegistroHumorService::class.java)
    fun getAnotacaoService(): AnotacaoService = retrofit.create(AnotacaoService::class.java)
    fun getAgendaService(): AgendaService = retrofit.create(AgendaService::class.java)
    fun getSolicitacaoAcessoService(): SolicitacaoAcessoService = retrofit.create(SolicitacaoAcessoService::class.java)
}