import sys
import zipfile
import shutil


def main():
    base_apk, classes_dex_dir, out_apk = sys.argv[1], sys.argv[2], sys.argv[3]
    shutil.copyfile(base_apk, out_apk)
    with zipfile.ZipFile(out_apk, "a", zipfile.ZIP_DEFLATED) as z:
        z.write(classes_dex_dir + "/classes.dex", "classes.dex")
    print("packed", out_apk)


if __name__ == "__main__":
    main()
