package com.trevorism.gcloud.service

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.trevorism.gcloud.schedule.model.ScheduledTask
import com.trevorism.http.HeadersHttpResponse
import com.trevorism.http.HttpClient
import com.trevorism.http.util.InvalidRequestException
import com.trevorism.https.SecureHttpClient
import com.trevorism.https.token.ObtainTokenStrategy

class TestSecureHttpClient implements SecureHttpClient{

    private static final String SINGLE_TASK_URL_PREFIX = "https://datastore.data.trevorism.com/object/scheduledtask/"

    private Gson gson = new GsonBuilder().disableHtmlEscaping().setDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").create()
    List<ScheduledTask> tasks = []

    static SecureHttpClient respondingWith(int statusCode) {
        Closure fail = { Object[] args -> throw new InvalidRequestException(new RuntimeException("status code: ${statusCode}"), statusCode) }
        [get: fail, post: fail, put: fail, delete: fail] as SecureHttpClient
    }

    @Override
    ObtainTokenStrategy getObtainTokenStrategy() {
        return null
    }

    @Override
    HttpClient getHttpClient() {
        return null
    }

    @Override
    String get(String url) {
        if(url == "https://datastore.data.trevorism.com/object/scheduledtask" || url == "https://datastore.data.trevorism.com/all/scheduledtask")
            return gson.toJson(tasks)
        if(tasks)
            return gson.toJson(tasks[0])
        return "{}"
    }

    @Override
    HeadersHttpResponse get(String url, Map<String, String> headers) {
        if(url.startsWith(SINGLE_TASK_URL_PREFIX)) {
            ScheduledTask matchingTask = tasks.find { it.id == url.substring(SINGLE_TASK_URL_PREFIX.length()) }
            return new HeadersHttpResponse(matchingTask ? gson.toJson(matchingTask) : "{}", headers)
        }
        return new HeadersHttpResponse(gson.toJson(tasks), headers)
    }

    @Override
    String post(String url, String body) {
        if(url == "https://datastore.data.trevorism.com/object/scheduledtask"){
            ScheduledTask task = gson.fromJson(body, ScheduledTask)
            tasks << task
            return gson.toJson(task)
        }
        return body
    }

    @Override
    HeadersHttpResponse post(String url, String body, Map<String, String> headers) {
        return new HeadersHttpResponse(body, headers)
    }

    @Override
    String put(String url, String body) {
        tasks.remove(0)
        ScheduledTask task = gson.fromJson(body, ScheduledTask)
        tasks << task
        return gson.toJson(task)
    }

    @Override
    HeadersHttpResponse put(String url, String body, Map<String, String> headers) {
        return null
    }

    @Override
    String patch(String url, String body) {
        return null
    }

    @Override
    HeadersHttpResponse patch(String url, String body, Map<String, String> headers) {
        return null
    }

    @Override
    String delete(String url) {
        tasks.remove(0)
        return "{}"
    }

    @Override
    HeadersHttpResponse delete(String url, Map<String, String> headers) {
        return new HeadersHttpResponse("{}", headers)
    }
}
