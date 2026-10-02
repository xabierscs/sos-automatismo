package com.inditex.sos.aftersales;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.WinBase.FILETIME;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.W32APIOptions;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class WindowsCredentialManager {
    public static final String TARGET = "SOS-Automatismo-Aftersales";
    private static final int CRED_TYPE_GENERIC = 1;

    public Optional<Credential> read() {
        return read(TARGET);
    }

    public Optional<Credential> read(String target) {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            return Optional.empty();
        }
        PointerByReference reference = new PointerByReference();
        if (!Advapi32Credentials.INSTANCE.CredReadW(
                new WString(target), CRED_TYPE_GENERIC, 0, reference)) {
            return Optional.empty();
        }
        Pointer pointer = reference.getValue();
        try {
            NativeCredential nativeCredential = new NativeCredential(pointer);
            nativeCredential.read();
            if (nativeCredential.UserName == null || nativeCredential.CredentialBlob == null
                    || nativeCredential.CredentialBlobSize <= 0) {
                return Optional.empty();
            }
            byte[] bytes = nativeCredential.CredentialBlob.getByteArray(
                    0, nativeCredential.CredentialBlobSize);
            String password = new String(bytes, StandardCharsets.UTF_16LE)
                    .replace("\u0000", "");
            String username = nativeCredential.UserName.toString();
            return username.isBlank() || password.isBlank()
                    ? Optional.empty() : Optional.of(new Credential(username, password));
        } finally {
            Advapi32Credentials.INSTANCE.CredFree(pointer);
        }
    }

    public record Credential(String username, String password) {
        @Override public String toString() {
            return "Credential[username=" + username + ", password=***]";
        }
    }

    interface Advapi32Credentials extends Library {
        Advapi32Credentials INSTANCE = Native.load(
                "Advapi32", Advapi32Credentials.class, W32APIOptions.UNICODE_OPTIONS);
        boolean CredReadW(WString targetName, int type, int flags, PointerByReference credential);
        void CredFree(Pointer credential);
    }

    @Structure.FieldOrder({"Flags", "Type", "TargetName", "Comment", "LastWritten",
            "CredentialBlobSize", "CredentialBlob", "Persist", "AttributeCount",
            "Attributes", "TargetAlias", "UserName"})
    public static class NativeCredential extends Structure {
        public int Flags;
        public int Type;
        public WString TargetName;
        public WString Comment;
        public FILETIME LastWritten;
        public int CredentialBlobSize;
        public Pointer CredentialBlob;
        public int Persist;
        public int AttributeCount;
        public Pointer Attributes;
        public WString TargetAlias;
        public WString UserName;

        public NativeCredential(Pointer pointer) { super(pointer, ALIGN_DEFAULT); }
    }
}
