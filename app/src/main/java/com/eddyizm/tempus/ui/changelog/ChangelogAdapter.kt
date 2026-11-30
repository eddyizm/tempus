package com.eddyizm.tempus.ui.changelog

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.eddyizm.tempus.R
import com.eddyizm.tempus.util.ChangelogRow
import com.google.android.material.color.MaterialColors

class ChangelogAdapter : ListAdapter<ChangelogRow, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ChangelogRow.VersionHeader -> R.layout.item_changelog_version
        is ChangelogRow.CategoryHeader -> R.layout.item_changelog_category
        is ChangelogRow.ChangeBullet -> R.layout.item_changelog_entry
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val view = inflater.inflate(viewType, parent, false)
        return when (viewType) {
            R.layout.item_changelog_version -> VersionViewHolder(view)
            R.layout.item_changelog_category -> CategoryViewHolder(view)
            R.layout.item_changelog_entry -> BulletViewHolder(view)
            else -> throw IllegalArgumentException("Unexpected viewType: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is ChangelogRow.VersionHeader -> (holder as VersionViewHolder).bind(row)
            is ChangelogRow.CategoryHeader -> (holder as CategoryViewHolder).bind(row)
            is ChangelogRow.ChangeBullet -> (holder as BulletViewHolder).bind(row)
        }
    }

    class VersionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val titleText: TextView = itemView.findViewById(R.id.versionTitle)

        fun bind(item: ChangelogRow.VersionHeader) {
            titleText.text = if (item.isNew) {
                "${item.versionName} • ${item.date} (New)"
            } else {
                "${item.versionName} • ${item.date}"
            }
        }
    }

    class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val categoryText: TextView = itemView.findViewById(R.id.categoryTitle)

        fun bind(item: ChangelogRow.CategoryHeader) {
            categoryText.text = item.title
        }
    }

    class BulletViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tagText: TextView = itemView.findViewById(R.id.itemTag)
        private val bulletText: TextView = itemView.findViewById(R.id.bulletText)

        fun bind(item: ChangelogRow.ChangeBullet) {
            val rawTag = item.categoryTag
            tagText.isVisible = !rawTag.isNullOrBlank()

            if (!rawTag.isNullOrBlank()) {
                tagText.text = rawTag.uppercase()

                val baseType = rawTag.substringBefore("(").lowercase()
                val (containerAttr, onContainerAttr) = when (baseType) {
                    "feat", "feature" ->
                        com.google.android.material.R.attr.colorPrimaryContainer to
                                com.google.android.material.R.attr.colorOnPrimaryContainer
                    "fix", "bugfix" ->
                        com.google.android.material.R.attr.colorErrorContainer to
                                com.google.android.material.R.attr.colorOnErrorContainer
                    else ->
                        com.google.android.material.R.attr.colorSecondaryContainer to
                                com.google.android.material.R.attr.colorOnSecondaryContainer
                }

                val bgColor = MaterialColors.getColor(itemView, containerAttr)
                val fgColor = MaterialColors.getColor(itemView, onContainerAttr)

                val pillDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f // Full pill radius regardless of height
                    setColor(bgColor)
                }

                tagText.background = pillDrawable
                tagText.setTextColor(fgColor)
            } else {
                tagText.background = null
            }

            bulletText.text = item.description
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChangelogRow>() {
        override fun areItemsTheSame(oldItem: ChangelogRow, newItem: ChangelogRow): Boolean =
            when {
                oldItem is ChangelogRow.VersionHeader && newItem is ChangelogRow.VersionHeader ->
                    oldItem.versionName == newItem.versionName
                oldItem is ChangelogRow.CategoryHeader && newItem is ChangelogRow.CategoryHeader ->
                    oldItem.id == newItem.id
                oldItem is ChangelogRow.ChangeBullet && newItem is ChangelogRow.ChangeBullet ->
                    oldItem.id == newItem.id
                else -> false
            }

        override fun areContentsTheSame(oldItem: ChangelogRow, newItem: ChangelogRow): Boolean =
            oldItem == newItem
    }
}