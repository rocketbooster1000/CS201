import java.util.PriorityQueue;

/**
 * Although this class has a history of several years,
 * it is starting from a blank-slate, new and clean implementation
 * as of Fall 2018.
 * <P>
 * Changes include relying solely on a tree for header information
 * and including debug and bits read/written information
 * 
 * @author Owen Astrachan
 *
 * Revise
 */

public class HuffProcessor {

	private class HuffNode implements Comparable<HuffNode> {
		HuffNode left;
		HuffNode right;
		int value;
		int weight;

		public HuffNode(int val, int count) {
			value = val;
			weight = count;
		}
		public HuffNode(int val, int count, HuffNode ltree, HuffNode rtree) {
			value = val;
			weight = count;
			left = ltree;
			right = rtree;
		}

		public int compareTo(HuffNode o) {
			return weight - o.weight;
		}
	}

	public static final int BITS_PER_WORD = 8;
	public static final int BITS_PER_INT = 32;
	public static final int ALPH_SIZE = (1 << BITS_PER_WORD); 
	public static final int PSEUDO_EOF = ALPH_SIZE;
	public static final int HUFF_NUMBER = 0xface8200;
	public static final int HUFF_TREE  = HUFF_NUMBER | 1;

	private boolean myDebugging = false;
	
	/**
	 * Create a HuffProcessor with debugging off
	 */
	public HuffProcessor() {
		this(false);
	}
	
	/**
	 * Create a HuffProcessor with debugging specified
	 * @param debug true if debugging on, else false
	 */
	public HuffProcessor(boolean debug) {
		myDebugging = debug;
	}

	private int[] getCounts(BitInputStream in){
		int[] numbers = new int[ALPH_SIZE];
		int a = in.readBits(BITS_PER_WORD);
		while (a != -1){
			numbers[a]++;
			a = in.readBits(BITS_PER_WORD);
		}
        
        return numbers;
	}
	
	private HuffNode makeTree(int[] counts){
		PriorityQueue<HuffNode> pq = new PriorityQueue<>();
        for(int i = 0; i<counts.length; i++) {
			if (counts[i] > 0){
                pq.add(new HuffNode(i,counts[i],null,null));
			}
   			
		}
		pq.add(new HuffNode(PSEUDO_EOF,1,null,null)); // account for PSE…

		while (pq.size() > 1) {
   			HuffNode left = pq.remove();
   			HuffNode right = pq.remove();
			HuffNode t = new HuffNode(0, left.weight+right.weight, left, right);

   			pq.add(t);
		}
		HuffNode root = pq.remove();
		return root;
	}

	private void makeEncodings(HuffNode root, String path, String[] encodings){
		if (root == null) return;
		if (root.left == null && root.right == null){
			encodings[root.value] = path;
		}else{
			makeEncodings(root.right, path+"1", encodings);
			makeEncodings(root.left, path+"0", encodings);
		}
		
	}

	private void writeTree(HuffNode root, BitOutputStream out){
        if (root == null) return;
        if (root.left == null && root.right ==  null){
            out.writeBits(1, 1);
			out.writeBits(BITS_PER_WORD + 1, root.value);
		}else{
			out.writeBits(1, 0);
			writeTree(root.left, out);
			writeTree(root.right, out);
		}

	}

	private void writeEncodings(String[] encodings, BitInputStream in, BitOutputStream out){
		int a = in.readBits(BITS_PER_WORD);
		while (a != -1){
			String code = encodings[a];
    		out.writeBits(code.length(), Integer.parseInt(code, 2));
			
    		a = in.readBits(BITS_PER_WORD);
		}
			String code = encodings[PSEUDO_EOF];
    		out.writeBits(code.length(), Integer.parseInt(code,2));
		
	}

	/**
	 * Compresses a file. Process must be reversible and loss-less.
	 *
	 * @param in
	 *            Buffered bit stream of the file to be compressed.
	 * @param out
	 *            Buffered bit stream writing to the output file.
	 */
	public void compress(BitInputStream in, BitOutputStream out){
        int[] counts = getCounts(in);
		HuffNode root = makeTree(counts);
		in.reset();
		out.writeBits(BITS_PER_INT, HUFF_TREE);
		writeTree(root, out);
		String[] encodings = new String[ALPH_SIZE+1];
		makeEncodings(root, "", encodings);
		writeEncodings(encodings, in, out);
		out.close();
	}

	/**
	 * Decompresses a file. Output file must be identical bit-by-bit to the
	 * original.
	 *
	 * @param in
	 *            Buffered bit stream of the file to be decompressed.
	 * @param out
	 *            Buffered bit stream writing to the output file.
	 */
	public void decompress(BitInputStream in, BitOutputStream out){

		int bits = in.readBits(BITS_PER_INT);
		if (bits != HUFF_TREE) {
			throw new HuffException("Invalid magic number " + bits);
		}
		HuffNode root = readTree(in);
		HuffNode current = root;
		while (true) {
			int bit = in.readBits(1);
			if (bit == -1) throw new HuffException("no pseudo eof");
			current = (bit == 0) ? current.left : current.right;
			if (current.left == null && current.right == null) {
				if (current.value == PSEUDO_EOF) break;
				else {
					out.writeBits(BITS_PER_WORD, current.value);
					current = root;
				}
			}
		}
		out.close();
	}

	private HuffNode readTree(BitInputStream in) {
		int bit = in.readBits(1);
		if (bit == -1) throw new HuffException("Invalid tree bit " + bit);
		if (bit == 0) {
			HuffNode left = readTree(in);
			HuffNode right = readTree(in);
			return new HuffNode(0, 0, left, right);
		}
		int value = in.readBits(BITS_PER_WORD + 1);
		return new HuffNode(value, 0, null, null);
	}
}