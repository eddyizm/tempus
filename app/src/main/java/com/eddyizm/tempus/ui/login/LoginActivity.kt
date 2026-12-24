package com.eddyizm.tempus.ui.login

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.media3.common.util.UnstableApi
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.eddyizm.tempus.databinding.ActivityLoginBinding
import com.eddyizm.tempus.R;
import com.eddyizm.tempus.helper.ThemeHelper
import com.google.android.material.tabs.TabLayoutMediator

private const val GREETER_IDX: Int = 0
private const val PERMISSIONS_IDX: Int = 1
private const val BACKUPS_IDX: Int = 2
private const val THEMES_IDX: Int = 3
private const val SERVERS_IDX: Int = 4


class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private var hideTabLayout: Boolean = false
    private var hideTopAppBar: Boolean = true
    private var selectedFragment: Int = GREETER_FRAGMENT
    private var readOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.enableThemeSwitch(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initIntentHandler()
        initEdgeToEdge()
        initTopAppBarLayout()
        initTabLayout()
    }

    private fun initIntentHandler() {
        hideTabLayout    = intent.getBooleanExtra("HIDE_TAB_LAYOUT", false)
        hideTopAppBar    = intent.getBooleanExtra("HIDE_TOPAPPBAR_LAYOUT", true)

        selectedFragment = intent.getIntExtra("SELECT_FRAGMENT", GREETER_FRAGMENT)
        readOnly = intent?.getBooleanExtra("READ_ONLY", false) ?: false
    }

    private fun initEdgeToEdge() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    private fun initTopAppBarLayout() {
        if (hideTopAppBar) {
            binding.topAppBar.visibility = View.GONE
            return
        }
        if (readOnly) binding.topAppBar.setTitle(R.string.la_server_information_title)
        binding.topAppBar.setOnClickListener { finish() }
        binding.topAppBar.setNavigationOnClickListener { finish() }
    }

    private fun initTabLayout() {

        binding.viewPager.adapter = ViewPagerAdapter(this)
        binding.viewPager.setCurrentItem(selectedFragment, false)

        if (hideTabLayout) {
            binding.tabLayout.visibility = View.GONE
            binding.viewPager.isUserInputEnabled = false
        }

        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                GREETER_FRAGMENT     -> getString(R.string.la_tab_greeter)
                PERMISSIONS_FRAGMENT -> getString(R.string.la_tab_permission)
                BACKUPS_FRAGMENT      -> getString(R.string.la_tab_backup)
                THEMES_FRAGMENT      -> getString(R.string.la_tab_themes)
                SERVERS_FRAGMENT     -> getString(R.string.la_tab_server)
                else -> ""
            }
        }.attach()
    }

    private inner class ViewPagerAdapter(activity: AppCompatActivity) : FragmentStateAdapter(activity) {
        override fun getItemCount(): Int = 5

        @OptIn(UnstableApi::class)
        override fun createFragment(position: Int): Fragment {
            return when (position) {
                GREETER_FRAGMENT -> {
                    binding.topAppBar.title = getString(R.string.la_appbar_greeter_title)
                    LoginGreeterFragment.newInstance(
                        singlePageMode = hideTabLayout
                    )
                }
                PERMISSIONS_FRAGMENT -> {
                    binding.topAppBar.title = getString(R.string.la_appbar_permission_title)
                    LoginPermissionFragment.newInstance(
                        singlePageMode = hideTabLayout
                    )
                }
                BACKUPS_FRAGMENT -> {
                    binding.topAppBar.title = getString(R.string.la_appbar_backup_title)
                    LoginBackupFragment.newInstance(
                        singlePageMode = hideTabLayout
                    )
                }
                THEMES_FRAGMENT -> {
                    binding.topAppBar.title = getString(R.string.la_appbar_themes_title)
                    LoginThemeFragment.newInstance(
                        singlePageMode = hideTabLayout
                    )
                }
                SERVERS_FRAGMENT -> {
                    binding.topAppBar.setTitle(
                        if (readOnly) R.string.la_server_information_title else R.string.la_appbar_server_title
                    )
                    LoginServerFragment.newInstance(
                        singlePageMode = hideTabLayout,
                        readOnly = readOnly
                    )
                }
                else -> LoginGreeterFragment.newInstance(
                    singlePageMode = hideTabLayout
                )
            }
        }
    }

    companion object {
        const val GREETER_FRAGMENT: Int = GREETER_IDX
        const val PERMISSIONS_FRAGMENT: Int = PERMISSIONS_IDX
        const val BACKUPS_FRAGMENT: Int = BACKUPS_IDX
        const val THEMES_FRAGMENT: Int = THEMES_IDX
        const val SERVERS_FRAGMENT: Int = SERVERS_IDX
    }
}
