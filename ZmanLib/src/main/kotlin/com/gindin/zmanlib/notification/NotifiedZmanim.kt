package com.gindin.zmanlib.notification

import com.gindin.zmanlib.zman.Zmanim
import java.io.File
import java.io.FileFilter
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.util.Calendar
import org.jetbrains.annotations.VisibleForTesting

/** Name of the file created to store the notified zmanim. */
private const val NOTIFIED_ZMANIM_FILE_EXTENSION = "notifiedZmanim"

private const val DAYS_TO_KEEP_STATE = 3

/** Keeps track of which zmanim we've already notified the user about for a given day. */
public class NotifiedZmanim : Serializable {

  public class Manager
  /**
   * @param notified the records held in memory, at most one for each day. A test passes a list of
   *   its own to see how many are held, which nothing else the manager does shows.
   */
  @VisibleForTesting
  internal constructor(private val notified: MutableList<NotifiedZmanim>) {

    public constructor() : this(ArrayList())

    private var filesDir: File? = null

    /**
     * Reads the saved records, leaving one record in memory for each day. A file too old to keep is
     * deleted along with its day's record, and an empty record from before the kept window is
     * dropped. It can run any number of times in a process.
     */
    public fun init(filesDir: File) {

      this.filesDir = filesDir

      val oldestToKeep = Calendar.getInstance()
      oldestToKeep.add(Calendar.DATE, -DAYS_TO_KEEP_STATE)
      val mills = oldestToKeep.timeInMillis

      // A record with nothing notified says no more than the new one get() would make, and one that
      // was never saved has no file whose age could drop it.
      val oldestDayToKeep = NotifiedZmanim(oldestToKeep)
      synchronized(notified) {
        notified.removeAll { it.notifiedTypes.isEmpty() && it.isForDayBefore(oldestDayToKeep) }
      }

      val files =
        filesDir.listFiles(
          FileFilter { pathname -> pathname.name.endsWith(NOTIFIED_ZMANIM_FILE_EXTENSION) }
        )

      if ((files == null) || files.isEmpty()) {
        return
      }

      // Clean up old files. Or read it in if it's not too old.
      for (file in files) {
        if (file.lastModified() < mills) {
          file.delete()
          synchronized(notified) { notified.removeAll { fileName(it) == file.name } }
        } else {
          restore(file)
        }
      }
    }

    public fun get(forDate: Calendar): NotifiedZmanim {

      val newNotifiedZmanim: NotifiedZmanim

      synchronized(notified) {
        for (notifiedZmanim in notified) {
          if (notifiedZmanim.isForDate(forDate)) {
            return notifiedZmanim
          }
        }

        newNotifiedZmanim = NotifiedZmanim(forDate)
        notified.add(newNotifiedZmanim)
      }

      return newNotifiedZmanim
    }

    // Saving is best effort: failing to write only loses the record of what the user was already
    //  told, which is not worth interrupting a notification for, so any failure is dropped.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    public fun save(notifiedZmanim: NotifiedZmanim) {

      val storedData = File(filesDir, fileName(notifiedZmanim))
      try {
        val oos = ObjectOutputStream(FileOutputStream(storedData, false))
        oos.writeObject(notifiedZmanim)
        oos.flush()
        oos.close()
      } catch (e: Exception) {
        // Urgh. Can't save... We're going to lose our state...
      }
    }

    /**
     * Forgets every record held in memory, as a newly started process has none. [init] merges the
     * files it reads into the records already held and keeps a record whose file is simply gone, so
     * deleting the files alone leaves their records here: the on-device tests, which wipe the app's
     * data between tests in one process, call this to keep one test's records out of the next.
     */
    @VisibleForTesting
    public fun forget() {
      synchronized(notified) { notified.clear() }
    }

    private fun fileName(record: NotifiedZmanim): String =
      "${record.year}_${record.month}_${record.date}.$NOTIFIED_ZMANIM_FILE_EXTENSION"

    // A record already held for the day stays the one held, since callers keep a reference to it,
    // and takes on whatever the file has notified. Types are only ever added to a day's record, so
    // neither the file's nor the held ones are lost. The held record is normally a superset of its
    // file, since each save writes it, so adding the file's types does not change the set a save
    // may be writing at the same time.
    private fun restore(storedData: File) {

      val restored = if (storedData.canRead()) read(storedData) else NotifiedZmanim()

      synchronized(notified) {
        val held = notified.find { it.isSameDay(restored) }
        if (held == null) {
          notified.add(restored)
        } else {
          held.notifiedTypes.addAll(restored.notifiedTypes)
        }
      }
    }

    // A file written by another version of this app, or a damaged one, can fail to deserialize in
    //  many ways (including linkage errors), and the record is only a hint about what the user was
    //  already told, so anything unreadable is replaced by an empty record.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun read(storedData: File): NotifiedZmanim {
      return try {
        ObjectInputStream(FileInputStream(storedData)).use { it.readObject() as NotifiedZmanim }
      } catch (e: Throwable) {
        NotifiedZmanim()
      }
    }
  }

  /** The date this applies to. */
  private val year: Int
  private val month: Int
  private val date: Int

  /** Which of the zmanim types have already been notified? */
  private val notifiedTypes: MutableSet<Zmanim.Type> = HashSet()

  public constructor(day: Calendar) {

    this.year = day.get(Calendar.YEAR)
    this.month = day.get(Calendar.MONTH)
    this.date = day.get(Calendar.DATE)
  }

  private constructor() {

    val day = Calendar.getInstance()
    this.year = day.get(Calendar.YEAR)
    this.month = day.get(Calendar.MONTH)
    this.date = day.get(Calendar.DATE)
  }

  private fun isForDate(other: Calendar): Boolean {

    return year == other.get(Calendar.YEAR) &&
      month == other.get(Calendar.MONTH) &&
      date == other.get(Calendar.DATE)
  }

  private fun isSameDay(other: NotifiedZmanim): Boolean {
    return year == other.year && month == other.month && date == other.date
  }

  private fun isForDayBefore(other: NotifiedZmanim): Boolean {
    return compareValuesBy(this, other, { it.year }, { it.month }, { it.date }) < 0
  }

  /**
   * Once the user has been notified about the specified type, then this method is invoked to note
   * that notification.
   */
  public fun notified(type: Zmanim.Type) {

    notifiedTypes.add(type)
  }

  public fun contains(type: Zmanim.Type): Boolean {
    return notifiedTypes.contains(type)
  }

  public companion object {

    @JvmField public val manager: Manager = Manager()

    private const val serialVersionUID: Long = 8982487060417217170L
  }
}
