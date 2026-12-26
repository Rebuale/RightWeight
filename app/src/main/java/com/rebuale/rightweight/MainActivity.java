package com.rebuale.rightweight;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import com.example.imagerecognition.R;

public class MainActivity extends AppCompatActivity {

    private TextView tvResult;
    private Button btnRunPython;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvResult = findViewById(R.id.tvResult);
        btnRunPython = findViewById(R.id.btnRunPython);

        // Inizializza il runtime Python se non è ancora avviato
        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }

        btnRunPython.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runPythonScript();
            }
        });
    }

    private void runPythonScript() {
        try {
            Python py = Python.getInstance();
            // Carica il modulo Python "app_logic.py" da app/src/main/python/
            PyObject pyModule = py.getModule("app_logic");

            // Esegue la funzione "elabora_dati" passandogli una stringa da Java
            PyObject result = pyModule.callAttr("elabora_dati", "Messaggio inviato da Java");

            // Mostra la risposta restituita da Python nell'interfaccia XML
            tvResult.setText(result.toString());
        } catch (Exception e) {
            tvResult.setText("Errore Python: " + e.getLocalizedMessage());
        }
    }
}
