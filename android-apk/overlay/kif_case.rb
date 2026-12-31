# Runs before the game. The game was written for Windows, where "Bag/x.png"
# finds "bag/x.PNG". Android does not, so look again ignoring case, but only
# when the exact name is missing.
module KifCase
  @dirs = {}

  class << self

    def listing(dir)
      stamp = File::Stat.new(dir).mtime   # changes when sprites are downloaded
      cached = @dirs[dir]
      return cached[1] if cached && cached[0] == stamp
      map = {}
      Dir.each_child(dir) { |n| map[n.downcase] = n }
      @dirs[dir] = [stamp, map]
      map
    rescue SystemCallError
      {}
    end

    # Real path for a relative path in any case, or nil. With any_ext a name
    # without extension also matches, as the engine does for images and sounds.
    def find(path, any_ext = false)
      return nil if !path.is_a?(String) || path.empty? || path.start_with?("/")
      parts = path.tr("\\", "/").split("/").reject { |p| p.empty? || p == "." }
      return nil if parts.empty? || parts.include?("..")
      real = "."
      parts.each_with_index do |part, i|
        map = listing(real)
        want = part.dup.force_encoding(Encoding::UTF_8).downcase
        name = map[want]
        if !name && any_ext && i == parts.length - 1
          %w[.png .gif .jpg .bmp .ogg .mp3 .wav .mid .wma .midi].each { |e| break if (name = map[want + e]) }
        end
        return nil if !name
        real = File.join(real, name)
      end
      real[2..-1]
    rescue ArgumentError, EncodingError
      nil
    end
  end
end

[[FileTest, :exist?], [FileTest, :file?], [FileTest, :directory?],
 [File, :exist?], [File, :exists?], [File, :file?], [File, :directory?]].each do |mod, name|
  next if !mod.respond_to?(name)
  original = mod.method(name)
  mod.define_singleton_method(name) do |path|
    next true if original.call(path)
    real = KifCase.find(path)
    real ? original.call(real) : false
  end
end

class File
  class << self
    alias_method :kif_open, :open
    def open(path, *args, **kw, &block)
      mode = args[0]
      reading = mode.nil? || (mode.is_a?(String) && mode.start_with?("r"))
      begin
        kif_open(path, *args, **kw, &block)
      rescue Errno::ENOENT
        real = reading && KifCase.find(path)
        raise if !real
        kif_open(real, *args, **kw, &block)
      end
    end
  end
end

if defined?(Bitmap)
  class Bitmap
    alias_method :kif_initialize, :initialize
    def initialize(*args)
      if args.length == 1 && args[0].is_a?(String)
        args = [KifCase.find(args[0], true) || args[0]]
      end
      kif_initialize(*args)
    end
  end
end

if defined?(Audio)
  module Audio
    class << self
      %w[bgm_play bgs_play me_play se_play].each do |name|
        next if !method_defined?(name)
        alias_method "kif_#{name}", name
        define_method(name) do |path, *rest|
          send("kif_#{name}", KifCase.find(path, true) || path, *rest)
        end
      end
    end
  end
end
