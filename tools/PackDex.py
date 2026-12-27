import os
import sys
import zipfile
import shutil


def main():
    base_apk, classes_dex_dir, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]
    jni_dir = sys.argv[4] if len(sys.argv) > 4 else None
    shutil.copyfile(base_apk, out_apk)
    with zipfile.ZipFile(out_apk, "a", zipfile.ZIP_DEFLATED) as z:
        z.write(classes_dex_dir + "/classes.dex", "classes.dex")
        if jni_dir and os.path.isdir(jni_dir):
            for abi in os.listdir(jni_dir):
                d = os.path.join(jni_dir, abi)
                if not os.path.isdir(d):
                    continue
                for f in os.listdir(d):
                    p = os.path.join(d, f)
                    if os.path.isfile(p):
                        z.write(p, "lib/" + abi + "/" + f)
    print("packed", out_apk)


if __name__ == "__main__":
    main()
