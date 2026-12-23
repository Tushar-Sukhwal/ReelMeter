package dev.reelmeter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

final class ProtectedFile {
    private static final int FORMAT=0x524d4501, HEADER=4+16+12;

    static boolean encrypted(byte[] file) {
        return file.length>=HEADER+16 && ByteBuffer.wrap(file).getInt()==FORMAT;
    }

    private static Cipher cipher(int mode,char[] password,byte[] header) throws GeneralSecurityException {
        byte[] salt=Arrays.copyOfRange(header,4,20);
        byte[] nonce=Arrays.copyOfRange(header,20,HEADER);
        PBEKeySpec spec=new PBEKeySpec(password,salt,600000,256);
        byte[] key=null;
        try {
            key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
            cipher.updateAAD(header);
            return cipher;
        } finally {
            spec.clearPassword();
            if (key!=null) Arrays.fill(key,(byte)0);
        }
    }

    static byte[] seal(byte[] data,char[] password) throws GeneralSecurityException {
        byte[] header=new byte[HEADER];
        new SecureRandom().nextBytes(header);
        ByteBuffer.wrap(header).putInt(FORMAT);
        byte[] body=cipher(Cipher.ENCRYPT_MODE,password,header).doFinal(data);
        return ByteBuffer.allocate(HEADER+body.length).put(header).put(body).array();
    }

    static Backup open(byte[] file,char[] password) throws GeneralSecurityException,IOException {
        if (!encrypted(file)) throw new IOException();
        byte[] data=cipher(Cipher.DECRYPT_MODE,password,Arrays.copyOf(file,HEADER))
                .doFinal(file,HEADER,file.length-HEADER);
        try { return Backup.read(new ByteArrayInputStream(data)); }
        finally { Arrays.fill(data,(byte)0); }
    }

    static byte[] read(InputStream input) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=input.read(buffer))!=-1;) {
            if (n==0 || out.size()+n>12*1024*1024+HEADER+16) throw new IOException();
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }
}
