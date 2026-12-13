package ru.mirea.itoutsource.android.security;

/** Storage abstraction; production implementation encrypts with Android Keystore. */
public interface TokenStorage {
  void save(String token);

  String load();

  void clear();
}
