package br.com.atlasfit

import java.net.URI
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

/** No API key in APK. One-time gateway token stays only in memory; no redirects or response logging. */
internal object CoachAiClient {
    fun validEndpoint(value:String):Boolean=runCatching{
        val u=URI(value)
        u.scheme=="https"&&u.host!=null&&u.userInfo==null&&u.query==null&&u.fragment==null&&u.path=="/v1/coach/refine"&&(u.port==-1||u.port==443)
    }.getOrDefault(false)
    fun refine(endpoint:String,gatewayToken:String,request:CoachAiRequest):JSONObject {
        require(validEndpoint(endpoint));require(gatewayToken.length in 16..512 && gatewayToken.none{it.isWhitespace()})
        val connection=URI(endpoint).toURL().openConnection() as HttpsURLConnection
        try{
            connection.instanceFollowRedirects=false;connection.connectTimeout=10000;connection.readTimeout=60000
            connection.requestMethod="POST";connection.doOutput=true
            connection.setRequestProperty("Content-Type","application/json; charset=utf-8")
            connection.setRequestProperty("Authorization","Bearer $gatewayToken")
            val bytes=request.body.toString().toByteArray(Charsets.UTF_8)
            require(bytes.size<=65536);connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use{it.write(bytes)}
            if(connection.responseCode!=200)throw IllegalStateException("Serviço indisponível")
            val result=connection.inputStream.buffered().use{input->
                val buf=ByteArray(4096);val out=java.io.ByteArrayOutputStream()
                while(true){val n=input.read(buf);if(n<0)break;if(out.size()+n>65536)error("Resposta excede limite");out.write(buf,0,n)}
                out.toString("UTF-8")
            }
            return JSONObject(result)
        }finally{connection.disconnect()}
    }
}
