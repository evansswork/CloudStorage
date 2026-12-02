package com.example.cloudstorage

import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.SimpleAdapter
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.cloudstorage.databinding.ActivityMainBinding
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // 4. Map bisa menyimpan teks dan ID drawable.
    var dataProvinsi: MutableList<Map<String, Any>> = ArrayList()
    lateinit var lvAdapter: SimpleAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val db = Firebase.firestore

        // 5. Pakai layout item yang dibuat di nomor 3.
        lvAdapter = SimpleAdapter(
            this,
            dataProvinsi,
            R.layout.list_item_with_image,
            arrayOf("Img", "Pro", "Ibu"),
            intArrayOf(R.id.imgLogo, R.id.text1, R.id.text2)
        )

        // 6. Gunakan Glide saat mengisi ImageView.
        lvAdapter.setViewBinder { view, data, _ ->
            if (view.id == R.id.imgLogo) {
                val imgView = view as ImageView
                val defaultImage = R.drawable.google_logo

                if (data is String && data.isNotEmpty()) {
                    Glide.with(this@MainActivity)
                        .load(data)
                        .placeholder(defaultImage)
                        .error(defaultImage)
                        .centerCrop()
                        .into(imgView)
                } else {
                    Glide.with(this@MainActivity).clear(imgView)
                    imgView.setImageResource(data as? Int ?: defaultImage)
                }

                true
            } else {
                false
            }
        }

        binding.lvData.adapter = lvAdapter

        binding.btSimpan.setOnClickListener {
            val provinsi = binding.etProvinsi.text.toString()
            val ibukota = binding.etIbukota.text.toString()

            tambahData(db, provinsi, ibukota)
        }

        binding.lvData.setOnItemLongClickListener { _, _, position, _ ->
            // 8. Ubah nilai dari Map menjadi String untuk ID dokumen.
            val namaProvinsi = dataProvinsi[position]["Pro"]?.toString()

            if (namaProvinsi != null) {
                db.collection("tbProvinsi")
                    .document(namaProvinsi)
                    .delete()
                    .addOnSuccessListener {
                        Log.d("Firebase", "$namaProvinsi Berhasil dihapus")
                        readData(db)
                    }
                    .addOnFailureListener {
                        Log.w("Firebase", it.message.toString())
                    }
            }

            true
        }

        readData(db)
    }

    fun tambahData(db: FirebaseFirestore, provinsi: String, ibukota: String) {
        val dataBaru = dtProvinsi(provinsi, ibukota)

        db.collection("tbProvinsi")
            .document(dataBaru.provinsi)
            .set(dataBaru)
            .addOnSuccessListener {
                binding.etProvinsi.setText("")
                binding.etIbukota.setText("")
                Log.d("Firebase", "${dataBaru.provinsi} Berhasil ditambahkan")
                readData(db)
            }
            .addOnFailureListener {
                Log.d("Firebase", it.message.toString())
            }
    }

    fun readData(db: FirebaseFirestore) {
        db.collection("tbProvinsi").get()
            .addOnSuccessListener { result ->
                dataProvinsi.clear()

                for (item in result) {
                    // 7. Pakai drawable lokal untuk gambar sementara.
                    val dt: MutableMap<String, Any> = HashMap(3)
                    dt["Img"] = R.drawable.google_logo
                    dt["Pro"] = item.data["provinsi"].toString()
                    dt["Ibu"] = item.data["ibukota"].toString()
                    dataProvinsi.add(dt)
                }

                lvAdapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                Log.d("Firebase", it.message.toString())
            }
    }
}