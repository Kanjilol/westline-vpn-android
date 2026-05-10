#!/usr/bin/env bash
set -euo pipefail

release_tag="android-deps-1.17.0"
base_url="https://github.com/Kanjilol/westline-vpn-android/releases/download/${release_tag}"
repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
lib_dir="${repo_root}/app/libs"
checksum_file="${lib_dir}/SHA256SUMS.txt"
files=("libbox.aar" "libbox-legacy.aar")

mkdir -p "${lib_dir}"

download() {
  local url="$1"
  local output="$2"
  if command -v curl >/dev/null 2>&1; then
    curl -fL "${url}" -o "${output}"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "${output}" "${url}"
  else
    echo "curl or wget is required" >&2
    exit 1
  fi
}

sha256_file() {
  local file="$1"
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "${file}" | awk '{print $1}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "${file}" | awk '{print $1}'
  else
    echo "sha256sum or shasum is required" >&2
    exit 1
  fi
}

echo "Downloading libbox checksums..."
download "${base_url}/SHA256SUMS.txt" "${checksum_file}"

for file in "${files[@]}"; do
  echo "Downloading ${file}..."
  download "${base_url}/${file}" "${lib_dir}/${file}"
done

for file in "${files[@]}"; do
  expected="$(awk -v name="${file}" '$2 == name || $2 == "*" name { print tolower($1) }' "${checksum_file}")"
  if [[ -z "${expected}" ]]; then
    echo "SHA256SUMS.txt does not contain checksum for ${file}" >&2
    exit 1
  fi

  actual="$(sha256_file "${lib_dir}/${file}")"
  if [[ "${actual}" != "${expected}" ]]; then
    echo "Checksum mismatch for ${file}. Expected ${expected}, got ${actual}" >&2
    exit 1
  fi
done

echo "libbox files downloaded and verified."
