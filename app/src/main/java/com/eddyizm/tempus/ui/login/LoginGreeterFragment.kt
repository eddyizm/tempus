package com.eddyizm.tempus.ui.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.eddyizm.tempus.databinding.FragmentLoginGreeterBinding
import com.eddyizm.tempus.ui.changelog.ChangelogAdapter
import com.eddyizm.tempus.ui.changelog.ChangelogViewModel
import kotlinx.coroutines.launch

private const val ARG_SINGLE_PAGE_MODE = "single_page_mode"

class LoginGreeterFragment : Fragment() {

    private var singlePageMode: Boolean = false
    private var _binding: FragmentLoginGreeterBinding? = null
    private val binding get() = _binding!!

    // Replace with your Hilt/Dagger/ViewModelProvider setup as needed
    private val viewModel: ChangelogViewModel by viewModels()
    private val changelogAdapter = ChangelogAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            singlePageMode = it.getBoolean(ARG_SINGLE_PAGE_MODE)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginGreeterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Smooth-scroll to the changelog section when tapped
        binding.scrollToChangelogPrompt.setOnClickListener {
            binding.greeterScrollView.smoothScrollTo(0, binding.changelogSectionTitle.top)
        }

        // Fade out the prompt as the user scrolls down
        binding.greeterScrollView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val fadeDistance = 160f
            val alpha = (1f - (scrollY / fadeDistance)).coerceIn(0f, 1f)
            binding.scrollToChangelogPrompt.alpha = alpha
            binding.scrollToChangelogPrompt.isClickable = alpha > 0.2f
        }

        binding.changelogRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = changelogAdapter
        }

        // Fill initial screen height so the changelog sits just below the fold
        view.doOnLayout { rootView ->
            if (rootView.height > 0 && binding.heroContainer.layoutParams.height != rootView.height) {
                binding.heroContainer.layoutParams = binding.heroContainer.layoutParams.apply {
                    height = rootView.height
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.changelogItems.collect { items ->
                    changelogAdapter.submitList(items)
                }
            }
        }
    }

    override fun onDestroyView() {
        binding.changelogRecyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun newInstance(singlePageMode: Boolean = false): LoginGreeterFragment =
            LoginGreeterFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_SINGLE_PAGE_MODE, singlePageMode)
                }
            }
    }
}