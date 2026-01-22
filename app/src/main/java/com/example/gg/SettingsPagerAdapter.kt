package com.example.gg

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class SettingsPagerAdapter(fragmentActivity: FragmentActivity) : FragmentStateAdapter(fragmentActivity) {

    override fun getItemCount(): Int = 3

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> EqualizerFragment()
            1 -> VPNFragment()
            2 -> UpdateFragment()
            else -> throw IllegalArgumentException("Invalid position: $position")
        }
    }
}

