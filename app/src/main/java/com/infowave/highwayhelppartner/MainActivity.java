package com.infowave.highwayhelppartner;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.gson.JsonObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    SwitchMaterial switchOnline;
    TextView tvStatus;
    ProgressBar loader;
    View btnEarnings, btnProfile;
    FusedLocationProviderClient fusedLocationClient;
    SessionManager sessionManager;

    Handler handler = new Handler(Looper.getMainLooper());
    Runnable runnable;
    boolean isOnline = false;
    AlertDialog jobDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // ASK NOTIFICATION PERMISSION (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        sessionManager = new SessionManager(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        switchOnline = findViewById(R.id.switchOnline);
        tvStatus = findViewById(R.id.tvStatus);
        loader = findViewById(R.id.loader);
        btnEarnings = findViewById(R.id.btnEarnings);
        btnProfile = findViewById(R.id.btnProfile);

        if (btnEarnings != null) {
            btnEarnings.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, EarningsActivity.class);
                startActivity(intent);
            });
        }

        if (btnProfile != null) {
            btnProfile.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, ProfileActivity.class);
                startActivity(intent);
            });
        }

        switchOnline.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 100);
                    switchOnline.setChecked(false);
                    return;
                }
                checkGpsAndGoOnline();
            } else {
                goOffline();
            }
        });
    }

    private void checkGpsAndGoOnline() {
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Please turn on GPS", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            switchOnline.setChecked(false);
        } else {
            goOnline();
        }
    }

    private void goOnline() {
        isOnline = true;
        tvStatus.setText("YOU ARE ONLINE 🟢");
        tvStatus.setTextColor(0xFF00C853);
        if (loader != null) loader.setVisibility(View.VISIBLE);
        startLocationUpdates();
        startJobPolling();
    }

    private void goOffline() {
        isOnline = false;
        tvStatus.setText("YOU ARE OFFLINE 🔴");
        tvStatus.setTextColor(0xFFFF3D00);
        if (loader != null) loader.setVisibility(View.INVISIBLE);
        handler.removeCallbacks(runnable);
        updateServerStatus(0.0, 0.0, 0);
    }

    private void startLocationUpdates() {
        LocationRequest request = LocationRequest.create();
        request.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);
        request.setInterval(10000);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(request, new LocationCallback() {
                @Override
                public void onLocationResult(LocationResult locationResult) {
                    if (isOnline && locationResult != null) {
                        Location loc = locationResult.getLastLocation();
                        updateServerStatus(loc.getLatitude(), loc.getLongitude(), 1);
                    }
                }
            }, Looper.getMainLooper());
        }
    }

    private void updateServerStatus(double lat, double lng, int status) {
        String mechId = sessionManager.getMechId();
        if(mechId == null) return;

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.updateStatus(mechId, lat, lng, status).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {}
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }

    private void startJobPolling() {
        runnable = new Runnable() {
            @Override
            public void run() {
                if (isOnline) {
                    checkForJobs();
                    handler.postDelayed(this, 5000);
                }
            }
        };
        handler.post(runnable);
    }

    private void checkForJobs() {
        if (jobDialog != null && jobDialog.isShowing()) return;

        String mechId = sessionManager.getMechId();
        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.getPendingRequests(mechId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().has("found") && response.body().get("found").getAsBoolean()) {
                        showJobAlert(response.body().getAsJsonObject("request"), response.body().getAsJsonObject("user"));
                    }
                }
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }

    private void showJobAlert(JsonObject request, JsonObject user) {
        try {
            MediaPlayer player = MediaPlayer.create(this, Settings.System.DEFAULT_NOTIFICATION_URI);
            player.start();
        } catch (Exception e) {}

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_new_job, null);
        builder.setView(view);
        builder.setCancelable(false);

        TextView tvIssue = view.findViewById(R.id.tvIssueType);
        TextView tvName = view.findViewById(R.id.tvCustomerName);
        Button btnAccept = view.findViewById(R.id.btnAccept);
        Button btnReject = view.findViewById(R.id.btnReject);

        String reqId = request.get("request_id").getAsString();
        String vehicle = request.get("vehicle_category").getAsString();
        String issue = request.get("issue_type").getAsString();
        String userName = user.get("name").getAsString();

        tvIssue.setText(vehicle + " - " + issue);
        tvName.setText("Customer: " + userName);

        jobDialog = builder.create();
        jobDialog.show();

        btnAccept.setOnClickListener(v -> acceptJob(reqId, request, user));
        btnReject.setOnClickListener(v -> jobDialog.dismiss());
    }

    private void acceptJob(String reqId, JsonObject request, JsonObject user) {
        String mechId = sessionManager.getMechId();
        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.acceptRequest(reqId, mechId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().get("success").getAsBoolean()) {
                        jobDialog.dismiss();
                        try {
                            Intent intent = new Intent(MainActivity.this, NavigationActivity.class);
                            intent.putExtra("request_id", reqId);
                            intent.putExtra("cust_lat", request.get("pickup_lat").getAsDouble());
                            intent.putExtra("cust_lng", request.get("pickup_long").getAsDouble());
                            intent.putExtra("cust_name", user.get("name").getAsString());
                            intent.putExtra("cust_phone", user.get("phone").getAsString());
                            intent.putExtra("issue", request.get("issue_type").getAsString());
                            startActivity(intent);
                        } catch (Exception e) {}
                    } else {
                        Toast.makeText(MainActivity.this, "Job already taken!", Toast.LENGTH_SHORT).show();
                        jobDialog.dismiss();
                    }
                }
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }
}