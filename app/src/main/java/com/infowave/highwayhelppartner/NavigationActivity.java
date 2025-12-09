package com.infowave.highwayhelppartner;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.gson.JsonObject;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NavigationActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private double custLat, custLng;
    private String custName, custPhone, issueType, requestId;
    private Button btnArrived;
    private boolean hasArrived = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_navigation);

        // Get Data (Ensure Request ID is passed from MainActivity)
        requestId = getIntent().getStringExtra("request_id"); // Make sure to pass this!
        custLat = getIntent().getDoubleExtra("cust_lat", 0.0);
        custLng = getIntent().getDoubleExtra("cust_lng", 0.0);
        custName = getIntent().getStringExtra("cust_name");
        custPhone = getIntent().getStringExtra("cust_phone");
        issueType = getIntent().getStringExtra("issue");

        TextView tvName = findViewById(R.id.tvCustName);
        TextView tvIssue = findViewById(R.id.tvIssue);
        Button btnCall = findViewById(R.id.btnCall);
        Button btnNavigate = findViewById(R.id.btnNavigate);
        btnArrived = findViewById(R.id.btnArrived);

        tvName.setText(custName);
        tvIssue.setText(issueType);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) mapFragment.getMapAsync(this);

        btnCall.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(Uri.parse("tel:" + custPhone));
            startActivity(intent);
        });

        btnNavigate.setOnClickListener(v -> {
            String uri = "google.navigation:q=" + custLat + "," + custLng;
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            intent.setPackage("com.google.android.apps.maps");
            if (intent.resolveActivity(getPackageManager()) != null) startActivity(intent);
        });

        // SINGLE BUTTON LOGIC (Arrived -> Completed)
        btnArrived.setOnClickListener(v -> {
            if (!hasArrived) {
                // Step 1: Mark Arrived
                updateStatus("ARRIVED", "0");
                btnArrived.setText("JOB DONE (ENTER BILL)");
                btnArrived.setBackgroundColor(0xFF4CAF50); // Change to Green
                hasArrived = true;
            } else {
                // Step 2: Mark Completed (Ask for Bill Amount)
                showBillDialog();
            }
        });
    }

    private void showBillDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Job Completed");
        builder.setMessage("Enter total bill amount to collect:");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        builder.setView(input);

        builder.setPositiveButton("COLLECT CASH", (dialog, which) -> {
            String amount = input.getText().toString();
            if (!amount.isEmpty()) {
                updateStatus("COMPLETED", amount);
                Toast.makeText(this, "Job Finished! Cash Collected.", Toast.LENGTH_LONG).show();
                finish(); // Go back to dashboard
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void updateStatus(String status, String amount) {
        if(requestId == null) return; // Safety check

        ApiInterface api = ApiClient.getClient().create(ApiInterface.class);
        api.updateJobStatus(requestId, status, amount).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body().get("success").getAsBoolean()) {
                    Toast.makeText(NavigationActivity.this, "Status: " + status, Toast.LENGTH_SHORT).show();
                }
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable t) {}
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        LatLng customerLoc = new LatLng(custLat, custLng);
        mMap.addMarker(new MarkerOptions()
                .position(customerLoc)
                .title(custName)
                .snippet(issueType)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(customerLoc, 15f));
    }
}