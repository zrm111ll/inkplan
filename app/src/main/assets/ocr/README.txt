PP-OCR Offline ONNX Model Directory
====================================

Place the following 3 files in this directory to bundle PP-OCRv4 / PP-OCRv5
directly inside the APK (100% offline, free, Apache-2.0):

  - det.onnx   (Text Detection model, e.g. ch_PP-OCRv4_det_infer.onnx)
  - rec.onnx   (Chinese+English Text Recognition model, e.g. ch_PP-OCRv4_rec_infer.onnx)
  - keys.txt   (Character dictionary, one character per line)

You can download them automatically before building by running:

  bash android-inkplan/scripts/download_ppocr_models.sh

Note:
Even without these files bundled, the app works out-of-the-box offline using
the bundled Google ML Kit Chinese Text Recognizer, and also lets you import
det.onnx / rec.onnx / keys.txt directly inside Settings on your phone.
