package com.example.lab7.coach;

import com.example.lab7.BuildConfig;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface CoachApi {
    class Message {
        String role, content;
        Message(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    class Request {
        final String model = BuildConfig.AI_MODEL;
        final double temperature = 0.35;
        final int max_tokens = 450;
        final List<Message> messages;
        Request(List<Message> messages) { this.messages = messages; }
    }

    class Choice { Message message; }
    class Reply {
        List<Choice> choices;
        String answer() {
            if (choices == null || choices.isEmpty() || choices.get(0) == null) return "";
            Message message = choices.get(0).message;
            return message == null || message.content == null ? "" : message.content.trim();
        }
    }

    @POST("chat/completions")
    Call<Reply> complete(@Body Request body);

    static CoachApi create(String url, String key) {
        HttpLoggingInterceptor log = new HttpLoggingInterceptor();
        if (BuildConfig.DEBUG) log.setLevel(HttpLoggingInterceptor.Level.BASIC);
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(100, TimeUnit.SECONDS)
                .callTimeout(110, TimeUnit.SECONDS)
                .followRedirects(false)
                .addInterceptor(chain -> {
                    okhttp3.Request request = chain.request();
                    if (!key.isEmpty()) request = request.newBuilder()
                            .header("Authorization", "Bearer " + key).build();
                    return chain.proceed(request);
                }).addInterceptor(log).build();
        return new Retrofit.Builder().baseUrl(url).client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(CoachApi.class);
    }
}
