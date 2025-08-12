package com.example.krisslogger;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.LayoutInflater;

public class MyKeyboardService extends InputMethodService {

    @Override
    public View onCreateInputView() {
        LayoutInflater inflater = (LayoutInflater) getSystemService(LAYOUT_INFLATER_SERVICE);
        View keyboardView = inflater.inflate(R.layout.keyboard_view, null);
        return keyboardView;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        // Aquí después guardaremos cada tecla que se presione en Firebase
    }
}
