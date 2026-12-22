package com.movtery.zalithlauncher.ui.dialog

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.databinding.ItemVulkanDriverBinding
import com.movtery.zalithlauncher.plugins.vulkan.VulkanDriver
import com.movtery.zalithlauncher.plugins.vulkan.VulkanDriverManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.ZHTools

class LocalVulkanDriverDialog(
    private val context: Context,
    private val onDriversChanged: () -> Unit = {}
) : AbstractSelectDialog(context) {
    override fun initDialog(recyclerView: RecyclerView) {
        setTitleText(R.string.setting_vulkan_icd_manage)
        setMessageText(R.string.setting_vulkan_icd_manage_desc)
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = VulkanDriverAdapter(context, onDriversChanged) {
            dismiss()
        }
    }

    private class VulkanDriverAdapter(
        private val context: Context,
        private val onDriversChanged: () -> Unit,
        private val onNoDrivers: () -> Unit
    ) : RecyclerView.Adapter<VulkanDriverAdapter.ViewHolder>() {
        private val drivers = VulkanDriverManager.getDrivers(context)
            .filterNot { it.system }
            .toMutableList()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(
                ItemVulkanDriverBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(drivers[position])
        }

        override fun getItemCount(): Int = drivers.size

        inner class ViewHolder(
            private val binding: ItemVulkanDriverBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(driver: VulkanDriver) {
                binding.driverName.text = driver.name
                binding.driverVersion.text = driver.version + " · " + driver.profile
                binding.driverDetails.text = driver.description.ifBlank { driver.summary }

                binding.delete.setOnClickListener {
                    val position = bindingAdapterPosition
                    if (position == RecyclerView.NO_POSITION) return@setOnClickListener

                    TipDialog.Builder(binding.root.context)
                        .setTitle(R.string.generic_warning)
                        .setMessage(R.string.setting_vulkan_icd_delete)
                        .setWarning()
                        .setConfirmClickListener {
                            val wasSelected = AllSettings.vulkanIcd.getValue() == driver.id
                            if (VulkanDriverManager.deleteDriver(context, driver.id)) {
                                if (wasSelected) {
                                    AllSettings.vulkanIcd.put(VulkanDriver.SYSTEM_ID).save()
                                }
                                drivers.removeAt(position)
                                notifyItemRemoved(position)
                                onDriversChanged()
                                if (drivers.isEmpty()) onNoDrivers()

                                if (wasSelected) {
                                    TipDialog.Builder(binding.root.context)
                                        .setTitle(R.string.generic_warning)
                                        .setMessage(R.string.setting_vulkan_icd_restart)
                                        .setWarning()
                                        .setConfirmClickListener { ZHTools.killProcess() }
                                        .showDialog()
                                }
                            } else {
                                TipDialog.Builder(binding.root.context)
                                    .setTitle(R.string.generic_error)
                                    .setMessage(R.string.setting_vulkan_icd_delete_failed)
                                    .showDialog()
                            }
                        }
                        .showDialog()
                }
            }
        }
    }
}
