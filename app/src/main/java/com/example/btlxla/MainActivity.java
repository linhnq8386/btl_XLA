package com.example.btlxla;

// Nhập lớp RectangleDrawView để cho phép người dùng vẽ hình chữ nhật trên ảnh
import com.example.btlxla.RectangleDrawView;

// Nhập các thư viện Android cần thiết cho giao diện, quyền, xử lý ảnh, v.v.
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

// Nhập các thư viện để xử lý giao diện toàn màn hình và quyền
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

// Nhập các thư viện OpenCV để xử lý ảnh (điều chỉnh độ sáng, làm mịn nền)
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

// Nhập các thư viện Java để xử lý file, thời gian và ngoại lệ
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Lớp chính của ứng dụng, kế thừa từ AppCompatActivity để tạo giao diện Android
public class MainActivity extends AppCompatActivity {

    // Hằng số cho yêu cầu chọn ảnh từ thư viện và yêu cầu quyền truy cập bộ nhớ
    private static final int PICK_IMAGE_REQUEST = 1; // Mã yêu cầu khi chọn ảnh
    private static final int STORAGE_PERMISSION_CODE = 100; // Mã yêu cầu quyền đọc bộ nhớ
    private static final int WRITE_PERMISSION_CODE = 101; // Mã yêu cầu quyền ghi bộ nhớ

    // Các thành phần giao diện:
    private ImageView originalImageView; // Hiển thị ảnh gốc được chọn từ thư viện
    private ImageView processedImageView; // Hiển thị ảnh sau khi xử lý (độ sáng, nền mịn)
    private SeekBar brightnessSeekBar; // Thanh trượt điều chỉnh độ sáng (-100 đến 100)
    private SeekBar smoothSeekBar; // Thanh trượt điều chỉnh độ mịn của nền (0 trở lên)
    private TextView brightnessLabel; // Nhãn hiển thị giá trị độ sáng hiện tại
    private TextView smoothLabel; // Nhãn hiển thị giá trị độ mịn hiện tại
    private TextView permissionDeniedText; // Thông báo khi quyền truy cập bị từ chối
    private RectangleDrawView rectangleDrawView; // View tùy chỉnh để người dùng vẽ hình chữ nhật
    private Button drawRectangleButton; // Nút bật/tắt chế độ vẽ hình chữ nhật
    private Bitmap selectedBitmap; // Lưu ảnh gốc được chọn từ thư viện
    private Bitmap processedBitmap; // Lưu ảnh đã xử lý (độ sáng, nền mịn)
    private boolean isDrawingMode = false; // Trạng thái chế độ vẽ hình chữ nhật (bật/tắt)
    private android.graphics.Rect userRectangle; // Lưu hình chữ nhật do người dùng vẽ

    // Handler và Runnable để debounce khi xử lý ảnh (tránh xử lý quá nhiều lần liên tiếp)
    private final Handler handler = new Handler(Looper.getMainLooper()); // Handler chạy trên luồng chính
    private final Runnable processImageRunnable = this::processImage; // Runnable gọi phương thức xử lý ảnh

    // Phương thức được gọi khi Activity khởi tạo
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this); // Kích hoạt chế độ hiển thị toàn màn hình
        setContentView(R.layout.activity_main); // Gán giao diện từ file activity_main.xml

        // Khởi tạo OpenCV, thoát ứng dụng nếu thất bại
        if (!OpenCVLoader.initDebug()) {
            finish(); // Đóng ứng dụng nếu OpenCV không tải được
            return;
        }

        // Liên kết các thành phần giao diện với mã Java
        originalImageView = findViewById(R.id.originalImageView); // ImageView cho ảnh gốc
        processedImageView = findViewById(R.id.processedImageView); // ImageView cho ảnh đã xử lý
        brightnessSeekBar = findViewById(R.id.brightnessSeekBar); // SeekBar điều chỉnh độ sáng
        smoothSeekBar = findViewById(R.id.smoothSeekBar); // SeekBar điều chỉnh độ mịn
        brightnessLabel = findViewById(R.id.brightnessLabel); // Nhãn hiển thị độ sáng
        smoothLabel = findViewById(R.id.smoothLabel); // Nhãn hiển thị độ mịn
        permissionDeniedText = findViewById(R.id.permissionDeniedText); // Thông báo quyền bị từ chối
        Button selectImageButton = findViewById(R.id.selectImageButton); // Nút chọn ảnh
        Button resetButton = findViewById(R.id.resetButton); // Nút đặt lại
        Button saveImageButton = findViewById(R.id.saveImageButton); // Nút lưu ảnh
        drawRectangleButton = findViewById(R.id.drawRectangleButton); // Nút bật/tắt vẽ hình chữ nhật
        rectangleDrawView = findViewById(R.id.rectangleDrawView); // View để vẽ hình chữ nhật

        // Cập nhật nhãn ban đầu cho độ sáng và độ mịn
        brightnessLabel.setText(getString(R.string.brightness_label) + ": " + (brightnessSeekBar.getProgress() - 100));
        smoothLabel.setText(getString(R.string.smooth_label) + ": " + smoothSeekBar.getProgress());

        // Xử lý sự kiện khi nhấn nút "Chọn ảnh"
        selectImageButton.setOnClickListener(v -> checkPermissionAndPickImage());

        // Xử lý sự kiện khi nhấn nút "Lưu ảnh"
        saveImageButton.setOnClickListener(v -> checkPermissionAndSaveImage());

        // Xử lý sự kiện khi nhấn nút "Đặt lại"
        resetButton.setOnClickListener(v -> {
            // Đặt lại các thanh trượt về giá trị mặc định
            brightnessSeekBar.setProgress(100); // Độ sáng về 0
            smoothSeekBar.setProgress(0); // Độ mịn về 0
            brightnessLabel.setText(getString(R.string.brightness_label) + ": " + (brightnessSeekBar.getProgress() - 100));
            smoothLabel.setText(getString(R.string.smooth_label) + ": " + 0);

            // Giải phóng bộ nhớ và xóa ảnh
            if (selectedBitmap != null) {
                selectedBitmap.recycle(); // Giải phóng bộ nhớ ảnh gốc
                selectedBitmap = null;
            }
            if (processedBitmap != null) {
                processedBitmap.recycle(); // Giải phóng bộ nhớ ảnh đã xử lý
                processedBitmap = null;
            }
            originalImageView.setImageBitmap(null); // Xóa ảnh gốc khỏi ImageView
            processedImageView.setImageBitmap(null); // Xóa ảnh đã xử lý khỏi ImageView
            rectangleDrawView.setDrawingEnabled(false); // Tắt chế độ vẽ
            drawRectangleButton.setText("Vẽ hình chữ nhật"); // Cập nhật văn bản nút
            isDrawingMode = false; // Thoát chế độ vẽ
            userRectangle = null; // Xóa hình chữ nhật do người dùng vẽ
        });

        // Xử lý sự kiện khi nhấn vào thông báo quyền bị từ chối (mở cài đặt ứng dụng)
        permissionDeniedText.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            Uri uri = Uri.fromParts("package", getPackageName(), null);
            intent.setData(uri);
            startActivity(intent); // Mở cài đặt để người dùng cấp quyền
        });

        // Xử lý sự kiện khi nhấn nút "Vẽ hình chữ nhật" để bật/tắt chế độ vẽ
        drawRectangleButton.setOnClickListener(v -> {
            isDrawingMode = !isDrawingMode; // Đảo trạng thái chế độ vẽ
            rectangleDrawView.setDrawingEnabled(isDrawingMode); // Cập nhật trạng thái cho view
            drawRectangleButton.setText(isDrawingMode ? "Hoàn tất vẽ" : "Vẽ hình chữ nhật"); // Cập nhật văn bản nút
            if (!isDrawingMode && userRectangle != null) {
                processImage(); // Xử lý lại ảnh nếu có hình chữ nhật mới
            }
        });

        // Thiết lập listener để nhận hình chữ nhật do người dùng vẽ
        rectangleDrawView.setOnRectangleDrawnListener(rect -> {
            userRectangle = rect; // Lưu hình chữ nhật do người dùng vẽ
            Toast.makeText(this, "Đã chọn hình chữ nhật", Toast.LENGTH_SHORT).show();
        });

        // Listener để xử lý thay đổi trên SeekBar (độ sáng và độ mịn)
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                // Cập nhật nhãn khi giá trị SeekBar thay đổi
                if (seekBar.getId() == R.id.brightnessSeekBar) {
                    brightnessLabel.setText(getString(R.string.brightness_label) + ": " + (progress - 100));
                } else if (seekBar.getId() == R.id.smoothSeekBar) {
                    smoothLabel.setText(getString(R.string.smooth_label) + ": " + progress);
                }
                // Nếu có ảnh, xử lý lại với giá trị mới
                if (selectedBitmap != null) {
                    debounceProcessImage(); // Gọi xử lý ảnh với độ trễ
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // Không xử lý khi bắt đầu chạm
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                // Không xử lý khi dừng chạm
            }
        };

        // Gán listener cho các SeekBar
        brightnessSeekBar.setOnSeekBarChangeListener(listener);
        smoothSeekBar.setOnSeekBarChangeListener(listener);
    }

    // Kiểm tra quyền đọc bộ nhớ trước khi chọn ảnh
    private void checkPermissionAndPickImage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+: Kiểm tra quyền READ_MEDIA_IMAGES
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        STORAGE_PERMISSION_CODE); // Yêu cầu quyền
            } else {
                pickImage(); // Mở thư viện ảnh nếu đã có quyền
            }
        } else {
            // Dưới Android 13: Kiểm tra quyền READ_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        STORAGE_PERMISSION_CODE); // Yêu cầu quyền
            } else {
                pickImage(); // Mở thư viện ảnh nếu đã có quyền
            }
        }
    }

    // Kiểm tra quyền ghi bộ nhớ trước khi lưu ảnh
    private void checkPermissionAndSaveImage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: Không cần quyền WRITE_EXTERNAL_STORAGE
            saveImage(); // Lưu ảnh trực tiếp
        } else {
            // Dưới Android 10: Kiểm tra quyền WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        WRITE_PERMISSION_CODE); // Yêu cầu quyền
            } else {
                saveImage(); // Lưu ảnh nếu đã có quyền
            }
        }
    }

    // Mở thư viện ảnh để người dùng chọn ảnh
    private void pickImage() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_IMAGE_REQUEST); // Gửi yêu cầu chọn ảnh
    }

    // Lưu ảnh đã xử lý vào bộ nhớ
    private void saveImage() {
        if (processedBitmap == null) {
            Toast.makeText(this, "Không có ảnh để lưu!", Toast.LENGTH_SHORT).show();
            return; // Thoát nếu không có ảnh
        }

        // Tạo tên file dựa trên thời gian hiện tại
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "IMG_" + timeStamp + ".jpg";

        try {
            // Tạo thư mục lưu ảnh trong Pictures/BTLXLA
            File directory = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "BTLXLA");
            if (!directory.exists()) {
                directory.mkdirs(); // Tạo thư mục nếu chưa tồn tại
            }
            File file = new File(directory, fileName);
            FileOutputStream outputStream = new FileOutputStream(file);
            processedBitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream); // Nén ảnh thành JPEG
            outputStream.flush();
            outputStream.close();

            // Cập nhật MediaStore để ảnh xuất hiện trong thư viện ảnh
            MediaStore.Images.Media.insertImage(getContentResolver(), file.getAbsolutePath(), fileName, "Ảnh được xử lý bởi BTLXLA");
            Toast.makeText(this, "Ảnh đã được lưu vào " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Lỗi khi lưu ảnh!", Toast.LENGTH_SHORT).show(); // Thông báo lỗi
        }
    }

    // Xử lý kết quả yêu cầu quyền
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == STORAGE_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pickImage(); // Mở thư viện ảnh nếu được cấp quyền
                permissionDeniedText.setVisibility(View.GONE); // Ẩn thông báo
            } else {
                // Kiểm tra xem người dùng có từ chối vĩnh viễn không
                boolean showRationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ?
                        shouldShowRequestPermissionRationale(Manifest.permission.READ_MEDIA_IMAGES) :
                        shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE);
                if (!showRationale) {
                    permissionDeniedText.setVisibility(View.VISIBLE); // Hiển thị thông báo
                }
            }
        } else if (requestCode == WRITE_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                saveImage(); // Lưu ảnh nếu được cấp quyền
                permissionDeniedText.setVisibility(View.GONE); // Ẩn thông báo
            } else {
                // Kiểm tra xem người dùng có từ chối vĩnh viễn không
                boolean showRationale = shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE);
                if (!showRationale) {
                    permissionDeniedText.setVisibility(View.VISIBLE); // Hiển thị thông báo
                }
            }
        }
    }

    // Tải ảnh từ URI và giảm kích thước để tối ưu bộ nhớ
    private Bitmap loadBitmapFromUri(Uri imageUri) {
        try {
            // Mở luồng dữ liệu từ URI
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            if (inputStream == null) return null; // Thoát nếu không mở được luồng

            // Lấy kích thước ảnh để tính tỷ lệ giảm
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();

            // Tính tỷ lệ giảm kích thước ảnh
            int scale = 1;
            int maxSize = 1024; // Kích thước tối đa
            if (options.outHeight > maxSize || options.outWidth > maxSize) {
                scale = (int) Math.pow(2, (int) Math.round(Math.log(maxSize /
                        (double) Math.max(options.outHeight, options.outWidth)) / Math.log(0.5)));
            }

            // Tải ảnh với tỷ lệ đã tính
            options.inJustDecodeBounds = false;
            options.inSampleSize = scale;
            inputStream = getContentResolver().openInputStream(imageUri);
            if (inputStream == null) return null; // Thoát nếu không mở được luồng

            Bitmap bitmap = BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();
            return bitmap;
        } catch (IOException e) {
            e.printStackTrace();
            return null; // Trả về null nếu có lỗi
        }
    }

    // Xử lý kết quả chọn ảnh từ thư viện
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri imageUri = data.getData();
            if (imageUri == null) return; // Thoát nếu không lấy được URI

            // Giải phóng bộ nhớ của ảnh cũ
            if (selectedBitmap != null) {
                selectedBitmap.recycle();
                selectedBitmap = null;
            }
            if (processedBitmap != null) {
                processedBitmap.recycle();
                processedBitmap = null;
            }

            // Tải ảnh mới
            selectedBitmap = loadBitmapFromUri(imageUri);
            if (selectedBitmap == null) return; // Thoát nếu không tải được ảnh

            originalImageView.setImageBitmap(selectedBitmap); // Hiển thị ảnh gốc
            userRectangle = null; // Đặt lại hình chữ nhật
            rectangleDrawView.setDrawingEnabled(false); // Tắt chế độ vẽ
            drawRectangleButton.setText("Vẽ hình chữ nhật"); // Cập nhật văn bản nút
            isDrawingMode = false; // Thoát chế độ vẽ
            processImage(); // Xử lý ảnh
        }
    }

    // Xử lý ảnh: điều chỉnh độ sáng và làm mịn nền
    private void processImage() {
        if (selectedBitmap == null) return; // Thoát nếu không có ảnh

        Mat src = new Mat(); // Ma trận lưu ảnh gốc
        Mat brightened = new Mat(); // Ma trận lưu ảnh sau khi điều chỉnh độ sáng
        try {
            // Chuyển Bitmap thành Mat để xử lý bằng OpenCV
            Utils.bitmapToMat(selectedBitmap, src);
            if (src.empty()) return; // Thoát nếu không chuyển được

            // Chuyển từ RGBA sang RGB nếu ảnh có kênh alpha
            if (src.channels() == 4) {
                Imgproc.cvtColor(src, src, Imgproc.COLOR_RGBA2RGB);
            }

            // Điều chỉnh độ sáng toàn bộ ảnh
            int brightnessValue = brightnessSeekBar.getProgress() - 100; // Giá trị từ -100 đến 100
            if (brightnessValue != 0) {
                src.convertTo(brightened, -1, 1, brightnessValue); // Thay đổi độ sáng
            } else {
                brightened = src.clone(); // Giữ nguyên nếu độ sáng là 0
            }

            // Khởi tạo mask và mô hình cho thuật toán GrabCut
            Mat mask = new Mat(brightened.rows(), brightened.cols(), CvType.CV_8U, Scalar.all(0));
            Mat bgdModel = new Mat(); // Mô hình nền
            Mat fgdModel = new Mat(); // Mô hình foreground

            // Sử dụng hình chữ nhật do người dùng vẽ hoặc mặc định
            Rect rect;
            if (userRectangle != null && userRectangle.width() > 0 && userRectangle.height() > 0) {
                // Tỷ lệ tọa độ từ kích thước view sang kích thước ảnh
                float scaleX = (float) src.cols() / originalImageView.getWidth();
                float scaleY = (float) src.rows() / originalImageView.getHeight();
                int left = (int) (userRectangle.left * scaleX);
                int top = (int) (userRectangle.top * scaleY);
                int right = (int) (userRectangle.right * scaleX);
                int bottom = (int) (userRectangle.bottom * scaleY);
                // Đảm bảo hình chữ nhật nằm trong giới hạn ảnh
                left = Math.max(0, left);
                top = Math.max(0, top);
                right = Math.min(src.cols(), right);
                bottom = Math.min(src.rows(), bottom);
                rect = new Rect(left, top, right - left, bottom - top); // Hình chữ nhật người dùng
            } else {
                // Hình chữ nhật mặc định nếu không có lựa chọn người dùng
                int margin = 50;
                rect = new Rect(margin, margin, brightened.cols() - 2 * margin, brightened.rows() - 2 * margin);
            }

            // Chạy thuật toán GrabCut để tách người và nền
            Imgproc.grabCut(brightened, mask, rect, bgdModel, fgdModel, 5, Imgproc.GC_INIT_WITH_RECT);

            // Tạo mask nhị phân: 1 cho foreground (người), 0 cho background (nền)
            Mat fgMask = new Mat();
            Core.compare(mask, new Scalar(Imgproc.GC_FGD), fgMask, Core.CMP_EQ);
            Core.compare(mask, new Scalar(Imgproc.GC_PR_FGD), mask, Core.CMP_EQ);
            Core.add(fgMask, mask, fgMask);

            // Làm mịn nền nếu cần
            int smoothLevel = smoothSeekBar.getProgress();
            if (smoothLevel > 0) {
                Mat blurred = new Mat();
                // Áp dụng bộ lọc Gaussian để làm mịn nền
                Imgproc.GaussianBlur(brightened, blurred, new Size(smoothLevel * 2 + 1, smoothLevel * 2 + 1), 0);

                // Kết hợp foreground và background
                Mat result = new Mat();
                brightened.copyTo(result, fgMask); // Sao chép foreground (người)
                Mat bgMask = new Mat();
                Core.bitwise_not(fgMask, bgMask); // Đảo ngược mask để lấy background
                Mat blurredBg = new Mat();
                blurred.copyTo(blurredBg, bgMask); // Sao chép background đã làm mịn
                Core.add(result, blurredBg, result); // Kết hợp foreground và background

                // Chuyển Mat thành Bitmap để hiển thị
                processedBitmap = Bitmap.createBitmap(result.cols(), result.rows(), Bitmap.Config.ARGB_8888);
                Utils.matToBitmap(result, processedBitmap);
                processedImageView.setImageBitmap(processedBitmap); // Hiển thị ảnh đã xử lý

                // Giải phóng bộ nhớ
                blurred.release();
                result.release();
                bgMask.release();
                blurredBg.release();
            } else {
                // Nếu không làm mịn, hiển thị ảnh đã điều chỉnh độ sáng
                processedBitmap = Bitmap.createBitmap(brightened.cols(), brightened.rows(), Bitmap.Config.ARGB_8888);
                Utils.matToBitmap(brightened, processedBitmap);
                processedImageView.setImageBitmap(processedBitmap); // Hiển thị ảnh
            }

            // Giải phóng bộ nhớ GrabCut
            mask.release();
            bgdModel.release();
            fgdModel.release();
            fgMask.release();
        } finally {
            // Giải phóng bộ nhớ của các ma trận
            src.release();
            brightened.release();
        }
    }

    // Debounce xử lý ảnh để tối ưu hiệu suất khi SeekBar thay đổi
    private void debounceProcessImage() {
        handler.removeCallbacks(processImageRunnable); // Hủy các lệnh xử lý trước đó
        handler.postDelayed(processImageRunnable, 200); // Chờ 200ms trước khi xử lý
    }

    // Lưu trạng thái ảnh và các giá trị khi xoay màn hình
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedBitmap != null) {
            outState.putParcelable("selectedBitmap", selectedBitmap); // Lưu ảnh gốc
        }
        if (processedBitmap != null) {
            outState.putParcelable("processedBitmap", processedBitmap); // Lưu ảnh đã xử lý
        }
        outState.putBoolean("isDrawingMode", isDrawingMode); // Lưu trạng thái chế độ vẽ
        if (userRectangle != null) {
            outState.putParcelable("userRectangle", userRectangle); // Lưu hình chữ nhật
        }
    }

    // Khôi phục trạng thái ảnh và các giá trị sau khi xoay màn hình
    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState != null) {
            if (savedInstanceState.containsKey("selectedBitmap")) {
                // Giải phóng Bitmap cũ trước khi khôi phục
                if (selectedBitmap != null) {
                    selectedBitmap.recycle();
                    selectedBitmap = null;
                }
                selectedBitmap = savedInstanceState.getParcelable("selectedBitmap");
                if (selectedBitmap != null) {
                    originalImageView.setImageBitmap(selectedBitmap); // Hiển thị ảnh gốc
                    processImage(); // Xử lý lại ảnh
                }
            }
            if (savedInstanceState.containsKey("processedBitmap")) {
                // Giải phóng Bitmap cũ trước khi khôi phục
                if (processedBitmap != null) {
                    processedBitmap.recycle();
                    processedBitmap = null;
                }
                processedBitmap = savedInstanceState.getParcelable("processedBitmap");
                if (processedBitmap != null) {
                    processedImageView.setImageBitmap(processedBitmap); // Hiển thị ảnh đã xử lý
                }
            }
            isDrawingMode = savedInstanceState.getBoolean("isDrawingMode", false); // Khôi phục chế độ vẽ
            rectangleDrawView.setDrawingEnabled(isDrawingMode); // Cập nhật trạng thái vẽ
            drawRectangleButton.setText(isDrawingMode ? "Hoàn tất vẽ" : "Vẽ hình chữ nhật"); // Cập nhật văn bản nút
            if (savedInstanceState.containsKey("userRectangle")) {
                userRectangle = savedInstanceState.getParcelable("userRectangle"); // Khôi phục hình chữ nhật
            }
        }
    }

    // Giải phóng tài nguyên khi Activity bị hủy
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (selectedBitmap != null) {
            selectedBitmap.recycle(); // Giải phóng bộ nhớ ảnh gốc
            selectedBitmap = null;
        }
        if (processedBitmap != null) {
            processedBitmap.recycle(); // Giải phóng bộ nhớ ảnh đã xử lý
            processedBitmap = null;
        }
    }
}