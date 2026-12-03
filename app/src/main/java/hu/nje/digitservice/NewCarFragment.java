package hu.nje.digitservice;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import hu.nje.digitservice.database.AppDatabase;
import hu.nje.digitservice.database.Car;
import hu.nje.digitservice.database.DatabaseProvider;

public class NewCarFragment extends Fragment {

    // Adatbázis összerendelése
    private static final String ARG_CAR_ID = "car_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private AppDatabase db;
    private SelectedCarViewModel carVm;
    private long editCarId = -1;

    private TextInputLayout layoutManufacturer;
    private TextInputLayout layoutModel;
    private TextInputLayout layoutPlate;
    private TextInputLayout layoutYear;

    private TextInputEditText editManufacturer;
    private TextInputEditText editModel;
    private TextInputEditText editPlate;
    private TextInputEditText editYear;
    private View saveButton;

    public NewCarFragment() {
        // Required empty public constructor
    }

    public static NewCarFragment newInstance(long carId) {
        NewCarFragment fragment = new NewCarFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_CAR_ID, carId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_new_car, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = DatabaseProvider.getDatabase(requireContext());
        carVm = new ViewModelProvider(requireActivity())
                .get(SelectedCarViewModel.class);

        layoutManufacturer = view.findViewById(R.id.layoutManufacturer);
        layoutModel = view.findViewById(R.id.layoutModel);
        layoutPlate = view.findViewById(R.id.layoutPlate);
        layoutYear = view.findViewById(R.id.layoutYear);

        editManufacturer = view.findViewById(R.id.editManufacturer);
        editModel = view.findViewById(R.id.editModel);
        editPlate = view.findViewById(R.id.editPlate);
        editYear = view.findViewById(R.id.editYear);
        saveButton = view.findViewById(R.id.buttonSave);

        saveButton.setOnClickListener(v -> saveCar());
        view.findViewById(R.id.buttonCancel).setOnClickListener(v -> closeFragment());

        Bundle args = getArguments();
        if (args != null && args.containsKey(ARG_CAR_ID)) {
            editCarId = args.getLong(ARG_CAR_ID, -1);
            saveButton.setEnabled(false);
            saveButton.setOnClickListener(v -> saveCar());
            ((com.google.android.material.button.MaterialButton) saveButton)
                    .setText("Módosítás mentése");
            loadCarForEdit();
        }
    }

    private void loadCarForEdit() {
        executor.execute(() -> {
            Car car = db.carDao().getCarById(editCarId);

            runOnUi(() -> {
                if (car == null) {
                    Toast.makeText(requireContext(),
                            "A kiválasztott autó már nem található.",
                            Toast.LENGTH_LONG).show();
                    closeFragment();
                    return;
                }

                editManufacturer.setText(car.getManufacturer());
                editModel.setText(car.getModel());
                editPlate.setText(car.getLicensePlate());
                editYear.setText(String.valueOf(car.getProductionYear()));
                carVm.select(car);
                saveButton.setEnabled(true);
            });
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    private void saveCar() {
        String manufacturer = getText(editManufacturer);
        String model = getText(editModel);
        String plate = getText(editPlate).toUpperCase();
        String yearText = getText(editYear);

        if (!validate(manufacturer, model, plate, yearText)) {
            return;
        }

        Car car = new Car(
                manufacturer,
                model,
                plate,
                Integer.parseInt(yearText)
        );

        boolean editing = editCarId != -1;
        if (editing) {
            car.setId(editCarId);
        }

        saveButton.setEnabled(false);

        executor.execute(() -> {
            try {
                if (editing) {
                    db.carDao().update(car);
                } else {
                    long newId = db.carDao().insert(car);
                    car.setId(newId);
                }

                // Mentés után visszatérés,állapot visszaküldés
                runOnUi(() -> {
                    carVm.select(car);
                    Toast.makeText(requireContext(),
                            editing ? "Autó adatai módosítva" : "Autó mentve",
                            Toast.LENGTH_SHORT).show();
                    closeFragment();
                });
            } catch (Exception e) {
                runOnUi(() -> {
                    saveButton.setEnabled(true);
                    Toast.makeText(requireContext(),
                            "Nem sikerült menteni az autót",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private boolean validate(String manufacturer, String model, String plate, String yearText) {
        boolean valid = true;

        layoutManufacturer.setError(null);
        layoutModel.setError(null);
        layoutPlate.setError(null);
        layoutYear.setError(null);

        //HIBAKEZELÉSEK
        if (TextUtils.isEmpty(manufacturer)) {
            layoutManufacturer.setError("A gyártó megadása kötelező");
            valid = false;
        }

        if (TextUtils.isEmpty(model)) {
            layoutModel.setError("A típus megadása kötelező");
            valid = false;
        }

        if (TextUtils.isEmpty(plate)) {
            layoutPlate.setError("A rendszám megadása kötelező");
            valid = false;
        }

        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        if (TextUtils.isEmpty(yearText)) {
            layoutYear.setError("Az évjárat megadása kötelező");
            valid = false;
        } else {
            try {
                int year = Integer.parseInt(yearText);
                if (year < 1900 || year > currentYear + 1) {
                    layoutYear.setError("Érvénytelen évjárat");
                    valid = false;
                }
            } catch (NumberFormatException e) {
                layoutYear.setError("Érvénytelen évjárat");
                valid = false;
            }
        }

        return valid;
    }

    private String getText(TextInputEditText editText) {
        return editText.getText() == null
                ? ""
                : editText.getText().toString().trim();
    }

    private void closeFragment() {
        getParentFragmentManager().popBackStack();
    }

    // Ez már csak az UI
    private void runOnUi(Runnable action) {
        Activity activity = getActivity();
        if (activity == null || !isAdded()) {
            return;
        }
        activity.runOnUiThread(action);
    }
}
