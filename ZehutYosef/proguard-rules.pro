# R8 rules for the :ZehutYosef release builds (both flavors).
#
# Nothing in this app needs a keep rule beyond what the AGP default file
#  (proguard-android-optimize.txt), the aapt2-generated manifest/resource rules and the libraries'
#  own consumer rules already provide. Checked, and why each needs nothing:
#  - AboutLibraries: About passes withFields(...) and withAutoDetect(false), so it never reflects over
#    R$string or loads library classes by name. It reads the library_*/license_* strings through
#    getIdentifier(); src/main/res/raw/keep.xml keeps them explicitly so that does not depend on the
#    shrinker's mode.
#  - About.LibraryComparator is Serializable only because LibsBuilder carries it through an Intent to
#    LibsActivity in the same process, where the renamed class name is the same on both ends.
#  - Assets (the book, fonts) are opened by literal paths, never by class names.
