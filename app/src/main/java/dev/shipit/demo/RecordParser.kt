package dev.shipit.demo

object RecordParser {

    init {
        System.loadLibrary("recordparser")
    }

    external fun parse(record: ByteArray): Int
}
