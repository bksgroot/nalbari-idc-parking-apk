package in.gov.nalbari.parking;

import android.view.View;
import android.widget.Button;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

public class PortraitCaptureActivity extends CaptureActivity {

    private boolean torchOn = false;

    @Override
    protected DecoratedBarcodeView initializeContent() {
        setContentView(R.layout.activity_custom_scanner);

        DecoratedBarcodeView barcodeView = findViewById(R.id.zxing_barcode_scanner);
        if (barcodeView.getStatusView() != null) {
            barcodeView.getStatusView().setVisibility(View.GONE);
        }

        Button btnCloseTop = findViewById(R.id.btnCloseTop);
        Button btnCloseBottom = findViewById(R.id.btnCloseBottom);
        Button btnFlash = findViewById(R.id.btnFlash);

        btnCloseTop.setOnClickListener(v -> finish());
        btnCloseBottom.setOnClickListener(v -> finish());

        btnFlash.setOnClickListener(v -> {
            if (torchOn) {
                barcodeView.setTorchOff();
                torchOn = false;
                btnFlash.setText("Flash");
            } else {
                barcodeView.setTorchOn();
                torchOn = true;
                btnFlash.setText("Flash On");
            }
        });

        return barcodeView;
    }
}
