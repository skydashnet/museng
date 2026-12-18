use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::{engine::general_purpose::STANDARD as B64, Engine as _};
use hmac::Hmac;
use pbkdf2::pbkdf2;
use rand::RngCore;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AmplopCadanganDto {
    pub format: String,
    pub salt_base64: String,
    pub iv_base64: String,
    pub payload_base64: String,
}

const FORMAT_CADANGAN: &str = "MUSEVAULT_BAK_V1";
const ITERASI_PBKDF2: u32 = 120_000;

fn turunkan_kunci_aes(kata_sandi: &str, salt: &[u8]) -> [u8; 32] {
    let mut kunci = [0u8; 32];
    let _ = pbkdf2::<Hmac<Sha256>>(kata_sandi.as_bytes(), salt, ITERASI_PBKDF2, &mut kunci);
    kunci
}

pub fn enkripsi_cadangan(teks_json: &str, kata_sandi: &str) -> Result<Vec<u8>, String> {
    let mut salt = [0u8; 16];
    let mut iv = [0u8; 12];
    let mut rng = rand::thread_rng();
    rng.fill_bytes(&mut salt);
    rng.fill_bytes(&mut iv);

    let kunci = turunkan_kunci_aes(kata_sandi, &salt);
    let cipher = Aes256Gcm::new_from_slice(&kunci).map_err(|_| "Gagal inisialisasi AES-256-GCM.")?;
    let cipher_teks = cipher
        .encrypt(Nonce::from_slice(&iv), teks_json.as_bytes())
        .map_err(|_| "Gagal mengenkripsi payload cadangan.")?;

    let amplop = AmplopCadanganDto {
        format: FORMAT_CADANGAN.to_string(),
        salt_base64: B64.encode(salt),
        iv_base64: B64.encode(iv),
        payload_base64: B64.encode(cipher_teks),
    };
    serde_json::to_vec(&amplop).map_err(|e| format!("Gagal serialisasi amplop: {e}"))
}

pub fn dekripsi_cadangan(data: &[u8], kata_sandi: &str) -> Result<String, String> {
    let amplop: AmplopCadanganDto =
        serde_json::from_slice(data).map_err(|_| "Format file cadangan tidak valid.")?;
    if amplop.format != FORMAT_CADANGAN {
        return Err("Versi format cadangan tidak dikenali.".to_string());
    }
    let salt = B64
        .decode(&amplop.salt_base64)
        .map_err(|_| "Salt base64 tidak valid.")?;
    let iv = B64
        .decode(&amplop.iv_base64)
        .map_err(|_| "IV base64 tidak valid.")?;
    let payload = B64
        .decode(&amplop.payload_base64)
        .map_err(|_| "Payload base64 tidak valid.")?;
    if iv.len() != 12 {
        return Err("Panjang IV AES-GCM tidak valid.".to_string());
    }

    let kunci = turunkan_kunci_aes(kata_sandi, &salt);
    let cipher = Aes256Gcm::new_from_slice(&kunci).map_err(|_| "Gagal inisialisasi dekripsi.")?;
    let polos = cipher
        .decrypt(Nonce::from_slice(&iv), payload.as_slice())
        .map_err(|_| "Kata sandi salah atau file cadangan rusak.")?;
    String::from_utf8(polos).map_err(|_| "Payload cadangan bukan UTF-8 valid.".to_string())
}

pub fn buat_salt_pin() -> String {
    let mut bytes = [0u8; 16];
    rand::thread_rng().fill_bytes(&mut bytes);
    B64.encode(bytes)
}

pub fn hitung_hash_pin(pin: &str, salt_base64: &str) -> String {
    let mut hasher = Sha256::new();
    hasher.update(format!("{salt_base64}:{pin}").as_bytes());
    B64.encode(hasher.finalize())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn enkripsi_dan_dekripsi_musebak_kompatibel_android() {
        let contoh = r#"{"versi":1,"daftarAkun":[{"id":"acc-1","alias":"Naruto"}]}"#;
        let terenkripsi = enkripsi_cadangan(contoh, "rahasia123").expect("enkripsi sukses");
        let hasil = dekripsi_cadangan(&terenkripsi, "rahasia123").expect("dekripsi sukses");
        assert_eq!(hasil, contoh);
        assert!(dekripsi_cadangan(&terenkripsi, "salah").is_err());
    }

    #[test]
    fn hash_pin_konsisten() {
        let salt = buat_salt_pin();
        assert_eq!(hitung_hash_pin("123456", &salt), hitung_hash_pin("123456", &salt));
        assert_ne!(hitung_hash_pin("123456", &salt), hitung_hash_pin("654321", &salt));
    }
}
