package com.example.cloudstorage

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.SimpleAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.cloudstorage.databinding.ActivityMainBinding
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import java.io.File

class MainActivity : AppCompatActivity() {

    companion object {
        private const val CLOUDINARY_CLOUD_NAME = "off3u5of"
        private const val UNSIGNED_UPLOAD_PRESET = "provinsi_upload"
        private var cloudinaryInitialized = false
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var lvAdapter: SimpleAdapter
    private val dataProvinsi: MutableList<Map<String, Any>> = ArrayList()

    private var selectedImageUri: Uri? = null
    private var cameraImageUri: Uri? = null

    private val pickImageFromGallery = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedImageUri = it
            binding.ivUpload.setImageURI(it)
        }
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraImageUri?.let {
                selectedImageUri = it
                binding.ivUpload.setImageURI(it)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!cloudinaryInitialized) {
            val config = mapOf("cloud_name" to CLOUDINARY_CLOUD_NAME)
            MediaManager.init(applicationContext, config)
            cloudinaryInitialized = true
        }

        val db = Firebase.firestore

        lvAdapter = SimpleAdapter(
            this,
            dataProvinsi,
            R.layout.list_item_with_image,
            arrayOf("Img", "Pro", "Ibu"),
            intArrayOf(R.id.imgLogo, R.id.text1, R.id.text2)
        )

        lvAdapter.setViewBinder { view, data, _ ->
            if (view.id == R.id.imgLogo) {
                val imageView = view as ImageView
                val defaultImage = R.drawable.google_logo
                val imageUrl = (data as? String)?.takeIf { it.isNotBlank() }

                Glide.with(this@MainActivity)
                    .load(imageUrl)
                    .placeholder(defaultImage)
                    .fallback(defaultImage)
                    .error(defaultImage)
                    .centerCrop()
                    .into(imageView)

                true
            } else {
                false
            }
        }

        binding.lvData.adapter = lvAdapter

        binding.ivUpload.setOnClickListener {
            showImagePickDialog()
        }

        binding.btSimpan.setOnClickListener {
            val provinsi = binding.etProvinsi.text.toString().trim()
            val ibukota = binding.etIbukota.text.toString().trim()

            if (provinsi.isEmpty() || ibukota.isEmpty()) {
                Toast.makeText(
                    this, "Isi provinsi dan ibu kota dulu", Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val uri = selectedImageUri
            if (uri == null) {
                tambahData(db, provinsi, ibukota, "")
            } else {
                uploadToCloudinary(db, uri, provinsi, ibukota)
            }
        }

        binding.lvData.setOnItemLongClickListener { _, _, position, _ ->
            val id = dataProvinsi[position].getValue("Id").toString()

            db.collection("tbProvinsi").document(id).delete()
                .addOnSuccessListener {
                    Log.d("Firebase", "$id Berhasil dihapus")
                    readData(db)
                }
                .addOnFailureListener {
                    Log.w("Firebase", "Gagal menghapus data", it)
                }

            true
        }

        readData(db)
    }

    private fun showImagePickDialog() {
        val options = arrayOf("Pilih dari Galeri", "Ambil Foto")

        AlertDialog.Builder(this)
            .setTitle("Pilih Gambar")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickImageFromGallery.launch("image/*")
                    1 -> {
                        try {
                            val imageFile = File(
                                cacheDir, "temp_image_${System.currentTimeMillis()}.jpg"
                            )
                            val uri = FileProvider.getUriForFile(
                                this, "$packageName.fileprovider", imageFile
                            )
                            cameraImageUri = uri
                            takePicture.launch(uri)
                        } catch (error: IllegalArgumentException) {
                            Log.e("Camera", "Cek FileProvider dan file_paths.xml", error)
                            Toast.makeText(
                                this, "Gagal menyiapkan kamera", Toast.LENGTH_SHORT
                            ).show()
                        } catch (error: ActivityNotFoundException) {
                            Log.e("Camera", "Aplikasi kamera tidak ditemukan", error)
                            Toast.makeText(
                                this, "Aplikasi kamera tidak ditemukan", Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            .show()
    }

    private fun uploadToCloudinary(
        db: FirebaseFirestore,
        uri: Uri,
        provinsi: String,
        ibukota: String
    ) {
        MediaManager.get().upload(uri)
            .unsigned(UNSIGNED_UPLOAD_PRESET)
            .option("folder", "cobaUpload")
            .callback(object : UploadCallback {
                override fun onStart(requestId: String?) {
                    Log.d("Cloudinary", "Upload started: $requestId")
                }

                override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {
                }

                override fun onSuccess(requestId: String?, resultData: Map<*, *>?) {
                    val imageUrl = resultData?.get("secure_url")?.toString().orEmpty()

                    if (imageUrl.isBlank()) {
                        Log.e("Cloudinary", "Respons upload tidak punya secure_url")
                        Toast.makeText(
                            this@MainActivity, "URL foto tidak tersedia", Toast.LENGTH_SHORT
                        ).show()
                        return
                    }

                    Log.d("Cloudinary", "Upload success: $imageUrl")
                    tambahData(db, provinsi, ibukota, imageUrl)
                }

                override fun onError(requestId: String?, error: ErrorInfo?) {
                    val message = error?.description ?: "Unknown error"
                    Log.e("Cloudinary", "Upload error: $message")
                    Toast.makeText(
                        this@MainActivity, "Upload gagal: $message", Toast.LENGTH_SHORT
                    ).show()
                }

                override fun onReschedule(requestId: String?, error: ErrorInfo?) {
                    Log.w("Cloudinary", "Upload reschedule: $requestId")
                }
            })
            .dispatch()
    }

    private fun tambahData(
        db: FirebaseFirestore,
        provinsi: String,
        ibukota: String,
        imageUrl: String
    ) {
        val dataBaru = dtProvinsi(provinsi, ibukota, imageUrl)

        db.collection("tbProvinsi").document(dataBaru.provinsi).set(dataBaru)
            .addOnSuccessListener {
                binding.etProvinsi.setText("")
                binding.etIbukota.setText("")
                binding.ivUpload.setImageResource(R.drawable.google_logo)
                selectedImageUri = null

                Log.d("Firebase", "${dataBaru.provinsi} Berhasil ditambahkan")
                readData(db)
            }
            .addOnFailureListener {
                Log.e("Firebase", "Gagal menyimpan data", it)
                Toast.makeText(this, "Gagal menyimpan data", Toast.LENGTH_SHORT).show()
            }
    }

    private fun readData(db: FirebaseFirestore) {
        db.collection("tbProvinsi").get()
            .addOnSuccessListener { result ->
                dataProvinsi.clear()

                for (item in result) {
                    val dt: MutableMap<String, Any> = HashMap(4)
                    dt["Id"] = item.id
                    dt["Img"] = item.getString("imageUrl")
                        ?: item.getString("imageurl").orEmpty()
                    dt["Pro"] = item.getString("provinsi").orEmpty()
                    dt["Ibu"] = item.getString("ibukota")
                        ?: item.getString("ibuKota").orEmpty()
                    dataProvinsi.add(dt)
                }

                lvAdapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                Log.e("Firebase", "Gagal membaca data", it)
            }
    }
}