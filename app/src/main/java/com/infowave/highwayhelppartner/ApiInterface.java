package com.infowave.highwayhelppartner;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.GET;
import retrofit2.http.POST;
import com.google.gson.JsonObject;

public interface ApiInterface {

    // 1. LOGIN
    @FormUrlEncoded
    @POST("mechanic_login.php")
    Call<JsonObject> loginMechanic(
            @Field("intent") String intent,
            @Field("phone") String phone,
            @Field("fcm_token") String fcmToken
    );

    // 2. REGISTER
    @FormUrlEncoded
    @POST("mechanic_register.php")
    Call<JsonObject> registerMechanic(
            @Field("intent") String intent,
            @Field("phone") String phone,
            @Field("name") String name,
            @Field("fcm_token") String fcmToken,
            @Field("skills") String skills,
            @Field("vehicle_type") String vehicleType,
            @Field("language") String language,
            @Field("state") String state,
            @Field("city") String city,
            @Field("profile_image") String profileImageBase64
    );

    // NEW: UI translation proxy (server calls Google)
    @POST("translate_ui.php")
    Call<JsonObject> translateUi(@Body JsonObject body);

    // 3. VERIFY OTP
    @FormUrlEncoded
    @POST("mechanic_verify_otp.php")
    Call<JsonObject> verifyOtp(
            @Field("phone") String phone,
            @Field("otp") String otp
    );

    // 4. GET CATEGORIES (Data)
    @GET("get_data.php")
    Call<JsonObject> getMetaData();

    // 5. UPDATE STATUS (Online/Offline & Location)
    @FormUrlEncoded
    @POST("mechanic_update.php")
    Call<JsonObject> updateStatus(
            @Field("mech_id") String mechId,
            @Field("lat") double lat,
            @Field("lng") double lng,
            @Field("is_online") int isOnline
    );

    // 6. GET REQUESTS (Job Dhoondna)
    @FormUrlEncoded
    @POST("mechanic_get_requests.php")
    Call<JsonObject> getPendingRequests(
            @Field("mech_id") String mechId
    );

    // 7. ACCEPT REQUEST
    @FormUrlEncoded
    @POST("mechanic_accept.php")
    Call<JsonObject> acceptRequest(
            @Field("request_id") String requestId,
            @Field("mech_id") String mechId
    );

    // 8. UPDATE JOB STATUS (Arrived/Completed)
    @FormUrlEncoded
    @POST("update_job_status.php")
    Call<JsonObject> updateJobStatus(
            @Field("request_id") String requestId,
            @Field("status") String status,
            @Field("amount") String amount
    );

    // 9. GET EARNINGS
    @FormUrlEncoded
    @POST("get_mechanic_history.php")
    Call<JsonObject> getEarnings(
            @Field("mech_id") String mechId
    );

    // 10. GET PROFILE
    @FormUrlEncoded
    @POST("get_mechanic_profile.php")
    Call<JsonObject> getProfile(
            @Field("mech_id") String mechId
    );
}