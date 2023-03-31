/*
 * Copyright (C) 2021-2025 The LineageOS Project
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#include <android-base/logging.h>
#include <android-base/properties.h>

#define _REALLY_INCLUDE_SYS__SYSTEM_PROPERTIES_H_
#include <sys/_system_properties.h>
#include <unistd.h>

#include <string>
#include <vector>

#include "vendor_init.h"

using android::base::GetProperty;

/* Variants */

struct variant_info {
    std::string hwc_value;
    std::string brand;
    std::string device;
    std::string marketname;
    std::string mod_device;
    std::string model;
    std::string build_fingerprint;
    bool nfc;
};

static const variant_info munch_in_info = {
    .hwc_value = "INDIA",
    .brand = "POCO",
    .device = "munch",
    .marketname = "POCO F4",
    .mod_device = "munch_in_global",
    .model = "22021211RI",
    .build_fingerprint = "POCO/munch_in/munch:13/RKQ1.211001.001/V816.0.12.0.ULMMIXM:user/release-keys",
    .nfc = true,
};

static const variant_info munch_global_info = {
    .hwc_value = "GLOBAL",
    .brand = "POCO",
    .device = "munch",
    .marketname = "POCO F4",
    .mod_device = "munch_global",
    .model = "22021211RG",
    .build_fingerprint = "POCO/munch_global/munch:13/RKQ1.211001.001/V816.0.12.0.ULMMIXM:user/release-keys",
    .nfc = true,
};

static const variant_info munch_info = {
    .hwc_value = "",
    .brand = "Redmi",
    .device = "munch",
    .marketname = "Redmi K40S",
    .mod_device = "munch_global",
    .model = "22021211RC",
    .build_fingerprint = "Redmi/munch/munch:13/RKQ1.211001.001/V816.0.12.0.ULMMIXM:user/release-keys",
    .nfc = true,
};

static const std::vector<variant_info> variants = {
    munch_in_info,
    munch_global_info,
    munch_info,
};

/* Property helpers */

static void property_override(const std::string& prop, const std::string& value,
                              bool add = true) {
    auto pi = (prop_info*)__system_property_find(prop.c_str());

    if (pi != nullptr) {
        __system_property_update(pi, value.c_str(), value.length());
    } else if (add) {
        __system_property_add(prop.c_str(), prop.length(), value.c_str(), value.length());
    }
}

static const std::vector<std::string> ro_props_default_source_order = {
    "odm.", "odm_dlkm.", "product.", "system.", "system_ext.", "vendor.", "vendor_dlkm.", "",
};

static void set_ro_build_prop(const std::string& prop, const std::string& value,
                              bool product = false) {
    std::string prop_name;

    for (const auto& source : ro_props_default_source_order) {
        if (product) {
            prop_name = "ro.product." + source + prop;
        } else {
            prop_name = "ro." + source + "build." + prop;
        }

        property_override(prop_name, value, true);
    }
}

#define FIND_AND_REMOVE(s, delimiter, variable_name)            \
    std::string variable_name = s.substr(0, s.find(delimiter)); \
    s.erase(0, s.find(delimiter) + delimiter.length());

#define APPEND_STRING(s, to_append) \
    s.append(" ");                  \
    s.append(to_append);

static const std::string kFingerprintDelimiter = "/";
static const std::string kFingerprintDelimiter2 = ":";

static std::string fingerprint_to_description(const std::string& fingerprint) {
    std::string build_fingerprint_copy = fingerprint;

    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter, brand)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter, product)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter2, device)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter, platform_version)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter, build_id)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter2, build_number)
    FIND_AND_REMOVE(build_fingerprint_copy, kFingerprintDelimiter, build_variant)

    std::string build_version_tags = build_fingerprint_copy;
    std::string description = product + "-" + build_variant;

    APPEND_STRING(description, platform_version)
    APPEND_STRING(description, build_id)
    APPEND_STRING(description, build_number)
    APPEND_STRING(description, build_version_tags)

    return description;
}

/* Variant selection */

static const std::string kHwcProp = "ro.boot.hwc";

static void set_variant_props(const variant_info& variant) {
    const auto& marketname = variant.marketname;

    set_ro_build_prop("brand", variant.brand, true);
    set_ro_build_prop("device", variant.device, true);
    set_ro_build_prop("marketname", marketname, true);
    set_ro_build_prop("mod_device", variant.mod_device, true);
    set_ro_build_prop("model", variant.model, true);

    property_override("vendor.usb.product_string", marketname, true);

    if (access("/system/bin/recovery", F_OK) != 0) {
        property_override("bluetooth.device.default_name", marketname, true);

        set_ro_build_prop("fingerprint", variant.build_fingerprint);
        property_override("ro.bootimage.build.fingerprint", variant.build_fingerprint);
        property_override("ro.build.description",
                          fingerprint_to_description(variant.build_fingerprint));
    }

    if (variant.nfc) {
        property_override("ro.boot.product.hardware.sku", "nfc");
    }
}

static void search_variant(const std::vector<variant_info>& variants) {
    std::string hwc_value = GetProperty(kHwcProp, "");

    for (const auto& variant : variants) {
        if (variant.hwc_value != "" && variant.hwc_value != hwc_value) {
            continue;
        }

        set_variant_props(variant);
        return;
    }
}

/* Dalvik heap */

static const std::string kHeapStartSizeProp = "dalvik.vm.heapstartsize";
static const std::string kHeapGrowthLimitProp = "dalvik.vm.heapgrowthlimit";
static const std::string kHeapSizeProp = "dalvik.vm.heapsize";
static const std::string kHeapMinFreeProp = "dalvik.vm.heapminfree";
static const std::string kHeapMaxFreeProp = "dalvik.vm.heapmaxfree";
static const std::string kHeapTargetUtilizationProp = "dalvik.vm.heaptargetutilization";

struct dalvik_heap_info {
    std::string heapstartsize;
    std::string heapgrowthlimit;
    std::string heapsize;
    std::string heapminfree;
    std::string heapmaxfree;
    std::string heaptargetutilization;
};

// 6 GB devices
static const dalvik_heap_info dalvik_heap_info_6144 = {
    .heapstartsize = "16m",
    .heapgrowthlimit = "256m",
    .heapsize = "512m",
    .heapminfree = "8m",
    .heapmaxfree = "32m",
    .heaptargetutilization = "0.5",
};

static void set_dalvik_heap() {
    const dalvik_heap_info* dhi = &dalvik_heap_info_6144;

    property_override(kHeapStartSizeProp, dhi->heapstartsize);
    property_override(kHeapGrowthLimitProp, dhi->heapgrowthlimit);
    property_override(kHeapSizeProp, dhi->heapsize);
    property_override(kHeapMinFreeProp, dhi->heapminfree);
    property_override(kHeapMaxFreeProp, dhi->heapmaxfree);
    property_override(kHeapTargetUtilizationProp, dhi->heaptargetutilization);
}

void vendor_load_properties() {
    search_variant(variants);
    set_dalvik_heap();
}
