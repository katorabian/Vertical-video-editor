package com.katorabian.video_editor

import android.location.Geocoder
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.DialogFragment
import com.katorabian.editor.common.extensions.saveResultCurrentNavigation
import com.katorabian.editor.model.CoordinatePoint
import com.katorabian.editor.model.Place
import com.katorabian.editor.databinding.FragmentPlacePickerBinding
import java.util.Locale

class PlacePickerDialogFragment : DialogFragment() {
    private var _binding: FragmentPlacePickerBinding? = null
    private val binding get() = checkNotNull(_binding)
    private var result: Place? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPlacePickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnPlaceDone.setOnClickListener { finishWithInput() }
        binding.etPlace.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                finishWithInput()
                true
            } else false
        }
    }

    private fun finishWithInput() {
        val address = binding.etPlace.text?.toString()?.trim().orEmpty()
        if (address.isEmpty()) {
            dismiss()
            return
        }
        val geo = runCatching {
            Geocoder(requireContext(), Locale.getDefault()).getFromLocationName(address, 1)
        }.getOrNull()?.firstOrNull()
        result = Place(
            placeName = geo?.featureName ?: address,
            placeAddress = geo?.getAddressLine(0) ?: address,
            coordinate = CoordinatePoint(geo?.latitude, geo?.longitude),
            city = geo?.locality,
            countryCode = geo?.countryCode
        )
        dismiss()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        saveResultCurrentNavigation(result)
        super.onDestroy()
    }
}